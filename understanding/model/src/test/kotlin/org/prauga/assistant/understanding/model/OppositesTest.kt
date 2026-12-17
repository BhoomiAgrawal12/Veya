// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.understanding.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OppositesTest {
    private val opposites = Opposites.parse("# comment\non off\nopen close # trailing\n")

    @Test
    fun aSwappedWordIsTheOpposite() {
        assertTrue(opposites.contradict("turn wifi on", "turn wifi off"))
        assertTrue(opposites.contradict("close the door", "open the door"))
    }

    @Test
    fun theSameOrUnrelatedWordsAreNot() {
        assertFalse(opposites.contradict("turn wifi on", "turn wifi on"))
        assertFalse(opposites.contradict("turn wifi on", "switch wifi on please"))
        assertFalse(opposites.contradict("lamp", "light"))
    }

    @Test
    fun bothWordsOnOneSideAreNotAContradiction() {
        assertFalse(opposites.contradict("turn it on and off", "turn it off"))
    }

    @Test
    fun noPairsNeverContradict() {
        assertFalse(Opposites.NONE.contradict("on", "off"))
    }

    @Test
    fun theShippedListIsData() {
        val shipped = Opposites.load()
        assertTrue(shipped.contradict("torch on", "torch off"))
        assertTrue(shipped.contradict("lock the phone", "unlock the phone"))
        assertFalse(shipped.contradict("torch on", "flashlight on"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun refusesALineThatIsNotAPair() {
        Opposites.parse("on off up")
    }
}
