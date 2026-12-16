// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.understanding.model

import java.util.Random
import kotlin.math.sqrt

/**
 * Cards and requests shaped like model 0.2.5's: built-in commands score about 0.72 on their card,
 * requests nothing should run about 0.61, below `none`. Each action also has a region of the user's
 * own phrasings ([phrasing]) the cards don't cover: those score near 0.6, so the model as shipped
 * abstains on them.
 */
class SyntheticWorld(
    val actions: Int = 6,
    val dimension: Int = 32,
    seed: Long = 7L,
) {
    private val random = Random(seed)
    val keys = List(actions) { "action.$it" }
    val cards = List(actions) { unit(gaussian()) }
    private val phrasings = List(actions) { orthogonal(cards[it]) }
    private val noise = List(actions) { orthogonal(cards[it]) }

    val space =
        ActionSpace(
            keys,
            FloatArray(actions * dimension) { cards[it / dimension][it % dimension] },
            dimension,
            Calibration(
                temperature = 0.02087f,
                noneScore = 0.62878f,
                abstainThreshold = 0.6f,
                clarifyMargin = 0.1f,
            ),
        )

    fun command(action: Int) =
        Example(near(cards[action], 0.72f, orthogonal(cards[action])), keys[action])

    /** A request nothing should run, just below `none` on [action]'s card, in its junk region. */
    fun outOfScope(action: Int) =
        Example(near(cards[action], 0.61f, mix(noise[action], orthogonal(cards[action]))), null)

    fun phrasing(action: Int, meant: Int = action) =
        Example(
            near(cards[action], 0.6f, mix(phrasings[action], orthogonal(cards[action]))),
            keys[meant],
        )

    val golden: List<Example> =
        (0 until actions).flatMap { listOf(command(it), command(it), outOfScope(it)) }

    fun correction(example: Example, text: String, learnedAt: Long, version: String = VERSION) =
        Correction(
            text,
            requireNotNull(example.target),
            emptyMap(),
            1,
            learnedAt,
            version,
            example.vector,
        )

    private fun mix(main: FloatArray, other: FloatArray): FloatArray =
        unit(FloatArray(dimension) { main[it] + MIX * other[it] })

    /** A unit vector at cosine [cosine] to [card], the rest along [away] (orthogonal to it). */
    private fun near(card: FloatArray, cosine: Float, away: FloatArray): FloatArray {
        val rest = orthogonalTo(away, card)
        val side = sqrt(1f - cosine * cosine)
        return FloatArray(dimension) { cosine * card[it] + side * rest[it] }
    }

    private fun orthogonal(card: FloatArray): FloatArray = orthogonalTo(gaussian(), card)

    private fun orthogonalTo(vector: FloatArray, card: FloatArray): FloatArray {
        var dot = 0f
        for (i in 0 until dimension) dot += vector[i] * card[i]
        return unit(FloatArray(dimension) { vector[it] - dot * card[it] })
    }

    private fun gaussian() = FloatArray(dimension) { random.nextGaussian().toFloat() }

    private fun unit(vector: FloatArray): FloatArray {
        var sum = 0f
        for (value in vector) sum += value * value
        val norm = sqrt(sum)
        return FloatArray(vector.size) { vector[it] / norm }
    }

    companion object {
        const val VERSION = "synthetic"
        private const val MIX = 0.3f
    }
}
