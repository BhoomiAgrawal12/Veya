// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.speech

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProsodyTest {
    @Test
    fun anAnswerIsSaidAsItIs() {
        assertEquals(
            listOf(Phrase("Timer set for 10 minutes.")),
            Prosody.shape("Timer set for 10 minutes.", Tone.ANSWER),
        )
    }

    @Test
    fun aQuestionRisesOnItsLastWords() {
        val phrases = Prosody.shape("Which Sam do you mean?", Tone.QUESTION)
        assertEquals(listOf("Which Sam do", "you mean?"), phrases.map { it.text })
        assertTrue(phrases.last().pitch > phrases.first().pitch)
    }

    @Test
    fun aShortQuestionRisesWhole() {
        val phrases = Prosody.shape("Which one?", Tone.QUESTION)
        assertEquals(1, phrases.size)
        assertTrue(phrases.single().pitch > 1f)
    }

    @Test
    fun anApologyIsLowerAndSlower() {
        val phrases = Prosody.shape("Sorry. I couldn't find Sam.", Tone.APOLOGY)
        assertTrue(phrases.all { it.pitch < 1f && it.rate < 1f })
        assertTrue(phrases.first().pauseMillis > 0)
    }

    @Test
    fun aGreetingOpensBrightThenAsks() {
        val phrases = Prosody.shape("Hi! What can I do for you?", Tone.GREETING)
        assertEquals("Hi!", phrases.first().text)
        assertTrue(phrases.first().pitch > 1.1f && phrases.first().pauseMillis > 0)
        assertTrue(phrases.last().pitch > phrases[1].pitch)
    }

    @Test
    fun nothingTrailsTheLastPhrase() {
        for (tone in Tone.entries) {
            assertEquals(tone.name, 0L, Prosody.shape("One. Two? Three.", tone).last().pauseMillis)
        }
    }

    @Test
    fun blankSaysNothing() {
        assertTrue(Prosody.shape("  ", Tone.GREETING).isEmpty())
    }
}
