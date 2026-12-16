// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.memory

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.prauga.assistant.context.Reminder
import org.prauga.assistant.context.ReminderState
import org.prauga.assistant.context.ReminderStore

/**
 * The user's reminders in the memory database. [current] is read on the request path and by the
 * call screen, so it lives in memory: [load] fills it and every write refreshes it.
 */
class RoomReminderStore
internal constructor(private val dao: ReminderDao, private val clock: () -> Long) : ReminderStore {
    private val mutex = Mutex()
    private val state = MutableStateFlow<List<Reminder>>(emptyList())

    override val current: StateFlow<List<Reminder>> = state.asStateFlow()

    suspend fun load() {
        mutex.withLock { refresh() }
    }

    override suspend fun add(at: Long, text: String): Reminder = mutex.withLock {
        val id =
            dao.insert(
                ReminderEntity(at = at, text = text.trim(), state = WAITING, createdAt = clock()),
            )
        refresh()
        state.value.first { it.id == id }
    }

    override suspend fun move(id: Long, at: Long): Reminder? = mutex.withLock {
        val moved = dao.move(id, at, WAITING) > 0
        refresh()
        if (moved) state.value.firstOrNull { it.id == id } else null
    }

    override suspend fun mark(id: Long, state: ReminderState) {
        mutex.withLock {
            dao.mark(id, state.name)
            refresh()
        }
    }

    override suspend fun remove(id: Long) {
        mutex.withLock {
            dao.delete(id)
            refresh()
        }
    }

    override suspend fun clear() {
        mutex.withLock {
            dao.deleteAll()
            refresh()
        }
    }

    private suspend fun refresh() {
        state.value = dao.all().map { Reminder(it.id, it.at, it.text, stateOf(it.state)) }
    }

    /** A state a later version wrote reads as missed, so the reminder still shows and can go. */
    private fun stateOf(name: String): ReminderState =
        ReminderState.entries.firstOrNull { it.name == name } ?: ReminderState.MISSED

    private companion object {
        val WAITING = ReminderState.WAITING.name
    }
}
