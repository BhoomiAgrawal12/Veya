// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.understanding.model

import kotlin.math.exp
import kotlin.math.ln

/**
 * The actions the model chooses among, as the adapter trainer and its exam see them: each one's
 * [keys] and card embedding in [vectors] (row by row), scored with [calibration] the way
 * [ModelUnderstanding] scores a request.
 */
class ActionSpace(
    val keys: List<String>,
    internal val vectors: FloatArray,
    val dimension: Int,
    val calibration: Calibration,
) {
    val size = keys.size
    private val at = keys.withIndex().associate { it.value to it.index }

    init {
        require(vectors.size == size * dimension) { "${vectors.size} floats for $size actions" }
    }

    /** The row of the action [key] names, [NONE] for doing nothing, or null for an unknown one. */
    fun indexOf(key: String?): Int? = if (key == null) NONE else at[key]

    /** Each action's score for [request], moved by [adapter] when there is one. */
    fun scores(request: FloatArray, adapter: Adapter?): FloatArray {
        val scores = FloatArray(size)
        dots(request, scores)
        if (adapter == null) return scores
        val residual = FloatArray(dimension)
        adapter.residual(request, FloatArray(adapter.rank), residual)
        val shifts = FloatArray(size)
        dots(residual, shifts)
        val biases = adapter.biases(keys)
        for (i in 0 until size) scores[i] += Adapter.capped(shifts[i] + biases[i])
        return scores
    }

    private fun dots(request: FloatArray, out: FloatArray) {
        var row = 0
        for (i in 0 until size) {
            var dot = 0f
            for (d in 0 until dimension) dot += vectors[row + d] * request[d]
            out[i] = dot
            row += dimension
        }
    }

    /**
     * The action Veya would run or offer first for [request], or [NONE] when it would abstain:
     * [ModelUnderstanding]'s decision without its writer, slots and confirmations.
     */
    fun decide(request: FloatArray, adapter: Adapter?): Int {
        if (size == 0) return NONE
        val scores = scores(request, adapter)
        val noneWeight = weigh(scores)
        var sum = noneWeight
        for (weight in scores) sum += weight
        var best = 0
        var second = -1
        for (i in 1 until size) {
            if (scores[i] > scores[best]) {
                second = best
                best = i
            } else if (second < 0 || scores[i] > scores[second]) {
                second = i
            }
        }
        if (noneWeight >= scores[best]) return NONE
        val top = scores[best] / sum
        val asks =
            second >= 0 &&
                scores[second] > noneWeight &&
                (top - scores[second] / sum < calibration.clarifyMargin ||
                    scores[second] == scores[best]) &&
                top + scores[second] / sum >= calibration.abstainThreshold
        return if (asks || top >= calibration.abstainThreshold) best else NONE
    }

    /** Turns [scores] into unnormalised probabilities in place; returns `none`'s. */
    private fun weigh(scores: FloatArray): Float {
        val none = calibration.noneScore
        var max = none
        for (score in scores) if (score > max) max = score
        for (i in scores.indices) scores[i] = exp((scores[i] - max) / calibration.temperature)
        return exp((none - max) / calibration.temperature)
    }

    /** −ln of the probability the model gives [target] (an action or [NONE]) for [request]. */
    fun loss(request: FloatArray, target: Int, adapter: Adapter?): Float {
        val scores = scores(request, adapter)
        val none = calibration.noneScore
        var max = none
        for (score in scores) if (score > max) max = score
        var sum = exp((none - max) / calibration.temperature)
        for (score in scores) sum += exp((score - max) / calibration.temperature)
        val picked = if (target == NONE) none else scores[target]
        return (ln(sum) - (picked - max) / calibration.temperature)
    }

    companion object {
        /** Doing nothing: abstaining. */
        const val NONE = -1
    }
}
