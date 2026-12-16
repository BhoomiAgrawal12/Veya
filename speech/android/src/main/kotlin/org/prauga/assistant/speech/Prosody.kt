// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.speech

/** What a reply is doing, which decides how it should sound. */
enum class Tone {
    ANSWER,
    QUESTION,
    APOLOGY,
    WARM,
}

/**
 * A stretch of speech with its own [pitch] and [rate], both relative to the voice's own (1 is
 * unchanged), followed by [pauseMillis] of silence.
 */
data class Phrase(
    val text: String,
    val pitch: Float = 1f,
    val rate: Float = 1f,
    val pauseMillis: Long = 0,
)

/**
 * How a reply is said. Shifting the phone's voice per phrase sounds worse than not shifting it,
 * because expression lives in contours, stress and voice quality that only a voice model can
 * produce, so every tone is said plainly until Veya's own voice performs it (docs/voice.md in
 * Veya-model).
 */
object Prosody {
    @Suppress("UNUSED_PARAMETER")
    fun shape(text: String, tone: Tone): List<Phrase> =
        text.trim().takeIf { it.isNotEmpty() }?.let { listOf(Phrase(it)) }.orEmpty()
}
