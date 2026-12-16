// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.context

/**
 * Something the user asked Veya to call them about at [at] (epoch milliseconds). [text] is worded
 * to follow "remind you" ("about the dentist", "to call mom"), and empty when they gave no reason.
 */
data class Reminder(
    val id: Long,
    val at: Long,
    val text: String,
    val state: ReminderState = ReminderState.WAITING,
)

enum class ReminderState {
    WAITING,
    RINGING,
    ANSWERED,
    MISSED,
}
