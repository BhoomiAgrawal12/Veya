// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.understanding.model

import kotlin.math.tanh

/**
 * What Veya learned of the user's own phrasings, on top of the frozen encoder: a low-rank residual
 * on the request embedding, `up · downᵀ · request`, plus a [bias] per action. Each action's score
 * moves by `CAP · tanh((card · residual + bias) / CAP)`, so it never moves more than [CAP] whatever
 * the adapter learned.
 *
 * [down] and [up] are `[dimension, rank]`, row by row. [version] names the model release whose
 * embeddings it was trained on; [learnedAt] and [examples] say when and from how many of the user's
 * choices.
 */
class Adapter(
    val version: String,
    val dimension: Int,
    val rank: Int,
    internal val down: FloatArray,
    internal val up: FloatArray,
    val bias: Map<String, Float>,
    val learnedAt: Long,
    val examples: Int,
) {
    init {
        require(down.size == dimension * rank && up.size == dimension * rank) {
            "Adapter of rank $rank does not fit dimension $dimension"
        }
    }

    /** Bytes the adapter takes in memory and on disk, give or take its action names. */
    val sizeBytes: Int
        get() = (down.size + up.size + bias.size) * Float.SIZE_BYTES

    /** Writes the residual for [request] to [out], using [inner] (at least [rank] long). */
    fun residual(request: FloatArray, inner: FloatArray, out: FloatArray) {
        inner.fill(0f, 0, rank)
        var at = 0
        for (d in 0 until dimension) {
            val value = request[d]
            for (j in 0 until rank) inner[j] += down[at + j] * value
            at += rank
        }
        at = 0
        for (d in 0 until dimension) {
            var sum = 0f
            for (j in 0 until rank) sum += up[at + j] * inner[j]
            out[d] = sum
            at += rank
        }
    }

    /** The [bias] of each of [keys], 0 for actions the adapter never saw. */
    fun biases(keys: List<String>): FloatArray = FloatArray(keys.size) { bias[keys[it]] ?: 0f }

    companion object {
        /**
         * The most an adapter moves any action's score: about two and a half of model 0.2.5's
         * temperatures, enough to turn a near miss into a pick, too little to make a request far
         * from every card read as a command.
         */
        const val CAP = 0.05f

        const val RANK = 8

        /** How far [raw] moves a score: about [raw] when small, never past ±[CAP]. */
        fun capped(raw: Float): Float = CAP * tanh(raw / CAP)

        /** Names an action the same way across cards, corrections and habits. */
        fun key(intentId: String, fixed: Map<String, String>): String =
            if (fixed.isEmpty()) intentId
            else fixed.toSortedMap().entries.joinToString(SEPARATOR, intentId + SEPARATOR)

        fun key(action: ModelAction): String = key(action.intentId, action.fixed)

        private const val SEPARATOR = "\u001f"
    }
}
