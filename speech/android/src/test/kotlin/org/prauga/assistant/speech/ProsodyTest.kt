// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.speech

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProsodyTest {
    @Test
    fun everyToneIsSaidPlainly() {
        for (tone in Tone.entries) {
            assertEquals(
                listOf(Phrase("Which Sam do you mean?")),
                Prosody.shape(" Which Sam do you mean? ", tone),
            )
        }
    }

    @Test
    fun blankSaysNothing() {
        assertTrue(Prosody.shape("  ", Tone.ANSWER).isEmpty())
    }
}
