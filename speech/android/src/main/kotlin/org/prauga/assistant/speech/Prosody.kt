// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.speech

/** What a reply is doing, which decides how it should sound. */
enum class Tone {
    ANSWER,
    QUESTION,
    APOLOGY,
    WARM,
    GREETING,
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
 * Expression by rules (docs/voice.md in Veya-model): a reply is cut into phrases whose pitch and
 * pace follow its [Tone]. A question lifts its last words, an apology sits lower and slower, a
 * greeting opens bright. Engines take pitch and rate per utterance, so contours are built from
 * phrases rather than markup an engine might read aloud.
 */
object Prosody {
    private val SENTENCE = Regex("(?<=[.!?])\\s+")
    private val WORD = Regex("\\s+")

    fun shape(text: String, tone: Tone): List<Phrase> {
        val sentences = text.trim().split(SENTENCE).filter { it.isNotBlank() }
        if (sentences.isEmpty()) return emptyList()
        return when (tone) {
            Tone.ANSWER -> sentences.map { Phrase(it) }
            Tone.WARM -> sentences.map { Phrase(it, WARM_PITCH, WARM_RATE, SENTENCE_PAUSE) }
            Tone.APOLOGY -> sentences.map { Phrase(it, LOW_PITCH, SLOW_RATE, SENTENCE_PAUSE) }
            Tone.QUESTION ->
                sentences.flatMapIndexed { i, s -> question(s, i == sentences.lastIndex) }
            Tone.GREETING ->
                listOf(Phrase(sentences.first(), BRIGHT_PITCH, BRIGHT_RATE, GREETING_PAUSE)) +
                    sentences.drop(1).flatMapIndexed { i, s ->
                        question(s, i == sentences.lastIndex - 1, base = WARM_PITCH)
                    }
        }.let { phrases -> phrases.dropLast(1) + phrases.last().copy(pauseMillis = 0) }
    }

    /** The last sentence of a question rises on its final words; earlier ones stay level. */
    private fun question(sentence: String, last: Boolean, base: Float = 1f): List<Phrase> {
        val words = sentence.split(WORD)
        if (!last || !sentence.endsWith('?') || words.size <= TAIL_WORDS) {
            return listOf(Phrase(sentence, if (last) RISE_PITCH * base else base))
        }
        return listOf(
            Phrase(words.dropLast(TAIL_WORDS).joinToString(" "), base),
            Phrase(words.takeLast(TAIL_WORDS).joinToString(" "), RISE_PITCH * base, TAIL_RATE),
        )
    }

    private const val TAIL_WORDS = 2
    private const val RISE_PITCH = 1.16f
    private const val TAIL_RATE = 0.96f
    private const val WARM_PITCH = 1.08f
    private const val WARM_RATE = 0.96f
    private const val LOW_PITCH = 0.9f
    private const val SLOW_RATE = 0.88f
    private const val BRIGHT_PITCH = 1.22f
    private const val BRIGHT_RATE = 1.05f
    private const val SENTENCE_PAUSE = 160L
    private const val GREETING_PAUSE = 140L
}
