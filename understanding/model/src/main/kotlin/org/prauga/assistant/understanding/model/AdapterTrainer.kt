// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.understanding.model

import java.util.Random
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * A request embedding and the action the user meant by it, [target] (an [Adapter.key]), or null
 * when nothing should run. [weight] is how much it counts.
 */
class Example(val vector: FloatArray, val target: String?, val weight: Float = 1f)

/**
 * Fits an [Adapter] to the user's examples: softmax cross-entropy over every action and `none`,
 * scored as [ActionSpace.scores] does, with a pull of `up` and the biases back to zero (the
 * unchanged model). Full batch, a fixed number of [steps] and a fixed [seed], so the same examples
 * always give the same adapter.
 */
class AdapterTrainer(
    private val rank: Int = Adapter.RANK,
    private val steps: Int = STEPS,
    private val learningRate: Float = LEARNING_RATE,
    private val decay: Float = DECAY,
    private val seed: Long = SEED,
) {
    /**
     * An adapter for [space] from what the user [taught], the [anchors] it must keep right
     * (built-in commands, requests that must abstain) and, weakly, how often they ran each action
     * ([habits], by [Adapter.key]). Examples for actions not in [space] are left out.
     */
    fun train(
        space: ActionSpace,
        taught: List<Example>,
        anchors: List<Example>,
        habits: Map<String, Int>,
        version: String,
        learnedAt: Long,
    ): Adapter {
        val known = taught.mapNotNull { known(space, it) }
        val examples = known + contrasts(space, known) + anchors.mapNotNull { known(space, it) }
        val run = Run(space, examples, habits)
        repeat(steps) { run.step() }
        val bias = HashMap<String, Float>()
        for (i in 0 until space.size) {
            val value = run.parameters[run.biasAt + i]
            if (abs(value) >= KEPT_BIAS) bias[space.keys[i]] = value
        }
        return Adapter(
            version,
            space.dimension,
            rank,
            run.parameters.copyOfRange(0, run.upAt),
            run.parameters.copyOfRange(run.upAt, run.biasAt),
            bias,
            learnedAt,
            taught.size,
        )
    }

    private class Known(val vector: FloatArray, val target: Int, val weight: Float)

    /**
     * For each taught request below `none`, one that must still abstain: as close to the same card,
     * the rest of it pointing anywhere. Without these, raising the card's whole neighbourhood would
     * fit the user's phrasings as well as learning the phrasings themselves.
     */
    private fun contrasts(space: ActionSpace, taught: List<Known>): List<Known> {
        val random = Random(seed + 1)
        val d = space.dimension
        return taught.mapNotNull { example ->
            if (example.target == ActionSpace.NONE) return@mapNotNull null
            val card = example.target * d
            var cosine = 0f
            for (k in 0 until d) cosine += space.vectors[card + k] * example.vector[k]
            if (cosine >= space.calibration.noneScore || cosine <= 0f) return@mapNotNull null
            val away = FloatArray(d) { random.nextGaussian().toFloat() }
            var along = 0f
            for (k in 0 until d) along += away[k] * space.vectors[card + k]
            for (k in 0 until d) away[k] -= along * space.vectors[card + k]
            var norm = 0f
            for (value in away) norm += value * value
            val side = sqrt(1f - cosine * cosine) / sqrt(norm)
            val vector = FloatArray(d) { cosine * space.vectors[card + it] + side * away[it] }
            Known(vector, ActionSpace.NONE, example.weight * CONTRAST_WEIGHT)
        }
    }

    private fun known(space: ActionSpace, example: Example): Known? {
        val target = space.indexOf(example.target) ?: return null
        if (example.vector.size != space.dimension || example.weight <= 0f) return null
        return Known(example.vector, target, example.weight)
    }

    /**
     * One training run: the parameters `down`, `up` and the biases in one array, and Adam's state.
     */
    private inner class Run(
        private val space: ActionSpace,
        private val examples: List<Known>,
        habits: Map<String, Int>,
    ) {
        private val n = space.size
        private val d = space.dimension
        val upAt = d * rank
        val biasAt = 2 * d * rank
        val parameters = FloatArray(biasAt + n)
        private val gradient = FloatArray(parameters.size)
        private val moment = FloatArray(parameters.size)
        private val velocity = FloatArray(parameters.size)
        private var t = 0

        /** Each example's unchanged scores, computed once: the encoder and cards never move. */
        private val base = Array(examples.size) { space.scores(examples[it].vector, null) }
        private val totalWeight = examples.sumOf { it.weight.toDouble() }.toFloat()
        private val habitShare = FloatArray(n)
        private val hasHabits: Boolean

        private val cardsUp = FloatArray(n * rank)
        private val inner = FloatArray(rank)
        private val innerGradient = FloatArray(rank)
        private val raw = FloatArray(n)
        private val slope = FloatArray(n)
        private val probability = FloatArray(n)
        private val cardsUpGradient = FloatArray(n * rank)

        init {
            val random = Random(seed)
            for (i in 0 until upAt) parameters[i] = random.nextGaussian().toFloat()
            var most = 0f
            habits.forEach { (key, count) ->
                val i = space.indexOf(key)
                if (i != null && i >= 0 && count > 0) {
                    habitShare[i] = ln(1.0 + count).toFloat()
                    most = maxOf(most, habitShare[i])
                }
            }
            hasHabits = most > 0f
            if (hasHabits) for (i in 0 until n) habitShare[i] /= most
        }

        fun step() {
            gradient.fill(0f)
            if (examples.isNotEmpty()) examplesGradient()
            if (hasHabits) habitGradient()
            // `down` stays free: with `up` at zero the adapter changes nothing, whatever `down` is.
            for (i in upAt until parameters.size) gradient[i] += decay * parameters[i]
            adam()
        }

        private fun examplesGradient() {
            val vectors = space.vectors
            cardsUp.fill(0f)
            for (i in 0 until n) {
                val row = i * d
                val out = i * rank
                for (k in 0 until d) {
                    val c = vectors[row + k]
                    val up = upAt + k * rank
                    for (j in 0 until rank) cardsUp[out + j] += c * parameters[up + j]
                }
            }
            cardsUpGradient.fill(0f)
            examples.forEachIndexed(::exampleGradient)
            for (i in 0 until n) {
                val row = i * d
                val out = i * rank
                for (k in 0 until d) {
                    val c = vectors[row + k]
                    val up = upAt + k * rank
                    for (j in 0 until rank) gradient[up + j] += c * cardsUpGradient[out + j]
                }
            }
        }

        private fun exampleGradient(e: Int, example: Known) {
            val request = example.vector
            inner.fill(0f)
            for (k in 0 until d) {
                val value = request[k]
                val down = k * rank
                for (j in 0 until rank) inner[j] += parameters[down + j] * value
            }
            val total = probabilities(base[e])
            val scale = example.weight / totalWeight / space.calibration.temperature
            innerGradient.fill(0f)
            for (i in 0 until n) {
                val target = if (i == example.target) 1f else 0f
                val g = (probability[i] / total - target) * scale * slope[i]
                gradient[biasAt + i] += g
                val row = i * rank
                for (j in 0 until rank) {
                    cardsUpGradient[row + j] += g * inner[j]
                    innerGradient[j] += cardsUp[row + j] * g
                }
            }
            for (k in 0 until d) {
                val value = request[k]
                val down = k * rank
                for (j in 0 until rank) gradient[down + j] += value * innerGradient[j]
            }
        }

        /**
         * Fills [probability] (unnormalised) and [slope] for the request in [inner] whose unchanged
         * scores are [base], and returns their sum with `none`'s weight.
         */
        private fun probabilities(base: FloatArray): Float {
            val temperature = space.calibration.temperature
            val noneScore = space.calibration.noneScore
            var max = noneScore
            for (i in 0 until n) {
                var sum = parameters[biasAt + i]
                val row = i * rank
                for (j in 0 until rank) sum += cardsUp[row + j] * inner[j]
                val bent = tanh(sum / Adapter.CAP)
                slope[i] = 1f - bent * bent
                raw[i] = base[i] + Adapter.CAP * bent
                if (raw[i] > max) max = raw[i]
            }
            var total = exp((noneScore - max) / temperature)
            for (i in 0 until n) {
                probability[i] = exp((raw[i] - max) / temperature)
                total += probability[i]
            }
            return total
        }

        /**
         * Pulls each bias towards [HABIT_BIAS] times its action's share of runs, at [HABIT_WEIGHT]:
         * a target, not a softmax, so actions the user never runs are not pushed down for it.
         */
        private fun habitGradient() {
            for (i in 0 until n) {
                val target = HABIT_BIAS * habitShare[i]
                gradient[biasAt + i] += HABIT_WEIGHT * (parameters[biasAt + i] - target)
            }
        }

        private fun adam() {
            t++
            val correctMoment = 1f - BETA1.pow(t)
            val correctVelocity = 1f - BETA2.pow(t)
            for (i in parameters.indices) {
                val g = gradient[i]
                moment[i] = BETA1 * moment[i] + (1f - BETA1) * g
                velocity[i] = BETA2 * velocity[i] + (1f - BETA2) * g * g
                val m = moment[i] / correctMoment
                val v = velocity[i] / correctVelocity
                parameters[i] -= learningRate * m / (sqrt(v) + EPSILON)
            }
        }
    }

    companion object {
        const val STEPS = 200
        const val LEARNING_RATE = 0.003f
        const val DECAY = 0.1f
        const val SEED = 20_261_216L

        /** Habits only say what the user runs, not what they say: a tenth of one example. */
        const val HABIT_WEIGHT = 0.1f

        /** The bias habits alone give the user's most-run action: half a temperature or so. */
        const val HABIT_BIAS = 0.01f

        const val CONTRAST_WEIGHT = 1f

        private const val KEPT_BIAS = 1e-4f
        private const val BETA1 = 0.9f
        private const val BETA2 = 0.999f
        private const val EPSILON = 1e-8f
    }
}
