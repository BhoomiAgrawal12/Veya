// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.reminders

data class ReminderCallUiState(
    val stage: Stage = Stage.LOADING,
    /** What the call is about, worded to follow "You wanted me to remind you". */
    val reason: String = "",
    val time: String = "",
    val voice: Boolean = false,
    val listening: Boolean = false,
    val level: Float = 0f,
    val heard: String = "",
    /** The user said something a call doesn't take. */
    val unclear: Boolean = false,
) {
    enum class Stage {
        LOADING,
        RINGING,
        TALKING,
        ENDED,
    }
}
