// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.capabilities.reminders

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import org.prauga.assistant.context.Reminder
import org.prauga.assistant.context.ReminderState
import org.prauga.assistant.context.ReminderStore

class FakeReminderStore : ReminderStore {
    private val state = MutableStateFlow<List<Reminder>>(emptyList())
    private var next = 1L

    override val current: StateFlow<List<Reminder>> = state

    override suspend fun add(at: Long, text: String): Reminder {
        val reminder = Reminder(next++, at, text.trim())
        state.update { (it + reminder).sortedBy(Reminder::at) }
        return reminder
    }

    override suspend fun move(id: Long, at: Long): Reminder? {
        val moved =
            state.value.firstOrNull { it.id == id }?.copy(at = at, state = ReminderState.WAITING)
        moved?.let { reminder ->
            state.update { list -> (list.filter { it.id != id } + reminder).sortedBy(Reminder::at) }
        }
        return moved
    }

    override suspend fun mark(id: Long, state: ReminderState) {
        this.state.update { list -> list.map { if (it.id == id) it.copy(state = state) else it } }
    }

    override suspend fun remove(id: Long) {
        state.update { list -> list.filter { it.id != id } }
    }

    override suspend fun clear() {
        state.value = emptyList()
    }
}
