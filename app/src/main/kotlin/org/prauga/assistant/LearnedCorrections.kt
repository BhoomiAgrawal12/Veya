// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant

import kotlinx.coroutines.flow.StateFlow
import org.prauga.assistant.understanding.model.Learning

/**
 * What Veya learned from the user's corrections, kept only on this phone: each time they picked an
 * action after Veya had no answer or asked. For screens that show what Veya knows.
 */
interface LearnedCorrections {
    /** How many corrections Veya keeps. */
    val learned: StateFlow<Int>

    /**
     * When Veya last learned the user's phrasings from them; null while it uses nothing learned.
     */
    val learning: StateFlow<Learning?>

    /** Forgets every correction and what Veya learned from them, here and in storage. */
    fun forget()
}
