// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.intent

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.prauga.assistant.intent.PatternMatcher.Companion.rule
import org.prauga.assistant.understanding.Lexicon

class RejectionsTest {
    private val lexicon = Lexicon.english()

    private val engine =
        IntentEngine(
            listOf(FakeHandler("battery", rule("battery", 0.95f))),
            FakeGate(),
            Utterance.Fillers.of(lexicon),
            rejections = Rejections.of(lexicon),
        )

    @Test
    fun hearsTheLexiconsWaysOfSayingItWasWrong() {
        listOf(
                "no",
                "Nope.",
                "wrong",
                "not that one",
                "no, that's wrong",
                "that's not what I meant",
                "not what i asked for",
                "I didn't mean that",
                "you got it wrong",
                "no wrong app",
            )
            .forEach { assertTrue(it, engine.rejects(it)) }
    }

    @Test
    fun aRequestOrAFollowUpIsNotARejection() {
        listOf("no, dad", "no 15 instead", "battery", "nobody", "wrong number on my bill", "   ")
            .forEach { assertFalse(it, engine.rejects(it)) }
    }

    @Test
    fun aLanguageWithoutThePhrasesHearsNone() {
        assertFalse(Rejections.NONE.heard(Utterance("no")))
    }
}
