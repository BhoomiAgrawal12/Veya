// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.reminders

sealed interface ReminderCallEvent {
    /** Shows the reminder [id], ringing until answered unless [answered]. */
    data class Show(val id: Long, val answered: Boolean, val microphone: Boolean) :
        ReminderCallEvent

    data object Answer : ReminderCallEvent

    data object Decline : ReminderCallEvent

    data object Snooze : ReminderCallEvent

    data object Done : ReminderCallEvent

    data object Listen : ReminderCallEvent

    data object FinishListening : ReminderCallEvent
}
