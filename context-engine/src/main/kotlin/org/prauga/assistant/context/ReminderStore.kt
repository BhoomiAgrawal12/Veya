// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.context

import kotlinx.coroutines.flow.StateFlow

/** The user's reminders, kept on the phone only; [current] is soonest first. */
interface ReminderStore {
    val current: StateFlow<List<Reminder>>

    suspend fun add(at: Long, text: String): Reminder

    /** Moves the reminder [id] to [at] and waits for it again; null when it is gone. */
    suspend fun move(id: Long, at: Long): Reminder?

    suspend fun mark(id: Long, state: ReminderState)

    suspend fun remove(id: Long)

    suspend fun clear()
}
