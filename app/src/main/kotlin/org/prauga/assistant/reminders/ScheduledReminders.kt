// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.reminders

import kotlinx.coroutines.flow.StateFlow
import org.prauga.assistant.context.Reminder
import org.prauga.assistant.context.ReminderState
import org.prauga.assistant.context.ReminderStore
import org.prauga.assistant.memory.RoomReminderStore

/**
 * The reminders with their alarms: every change to a reminder sets or clears the alarm that rings
 * for it, so the database stays the one record of what Veya will call about.
 */
class ScheduledReminders(
    private val store: RoomReminderStore,
    private val alarms: ReminderAlarms,
    private val calls: ReminderCalls,
    private val clock: () -> Long = System::currentTimeMillis,
) : ReminderStore {
    override val current: StateFlow<List<Reminder>> = store.current

    suspend fun load() = store.load()

    fun find(id: Long): Reminder? = current.value.firstOrNull { it.id == id }

    override suspend fun add(at: Long, text: String): Reminder =
        store.add(at, text).also(alarms::schedule)

    override suspend fun move(id: Long, at: Long): Reminder? {
        calls.dismiss(id)
        alarms.cancelHangUp(id)
        return store.move(id, at)?.also(alarms::schedule)
    }

    override suspend fun mark(id: Long, state: ReminderState) = store.mark(id, state)

    override suspend fun remove(id: Long) {
        alarms.cancel(id)
        calls.dismiss(id)
        store.remove(id)
    }

    override suspend fun clear() {
        current.value.forEach {
            alarms.cancel(it.id)
            calls.dismiss(it.id)
        }
        store.clear()
    }

    /** Its time came: rings, and hangs up later unless answered. False when it can't ring. */
    suspend fun ring(id: Long): Boolean {
        load()
        val reminder = find(id)?.takeIf { it.state == ReminderState.WAITING } ?: return false
        // A reminder moved since its alarm was set waits for its new alarm.
        if (reminder.at > clock() + EARLY_MILLIS) return false
        store.mark(id, ReminderState.RINGING)
        if (!calls.ring(reminder)) {
            store.mark(id, ReminderState.MISSED)
            return false
        }
        alarms.hangUp(id, clock() + ReminderCalls.RING_MILLIS)
        return true
    }

    suspend fun answer(id: Long): Reminder? {
        load()
        calls.dismiss(id)
        alarms.cancelHangUp(id)
        val reminder = find(id) ?: return null
        store.mark(id, ReminderState.ANSWERED)
        return reminder
    }

    /** Declined, or rang out: becomes a missed call the user can open later. */
    suspend fun miss(id: Long) {
        load()
        val reminder = find(id)?.takeIf { it.state == ReminderState.RINGING } ?: return
        alarms.cancelHangUp(id)
        calls.stopRinging(id)
        store.mark(id, ReminderState.MISSED)
        calls.missed(reminder)
    }

    /**
     * Sets every alarm again after the clock changed or, with [rebooted], after a restart, which
     * also clears alarms and notifications: a reminder whose time passed while the phone was off
     * becomes a missed call, and one answered before the restart is done.
     */
    suspend fun restore(rebooted: Boolean) {
        load()
        val now = clock()
        current.value.forEach { reminder ->
            when (reminder.state) {
                ReminderState.WAITING ->
                    if (reminder.at > now) alarms.schedule(reminder) else missedWhileAway(reminder)
                ReminderState.RINGING -> if (rebooted) missedWhileAway(reminder)
                ReminderState.ANSWERED -> if (rebooted) store.remove(reminder.id)
                ReminderState.MISSED -> if (rebooted) calls.missed(reminder)
            }
        }
    }

    private suspend fun missedWhileAway(reminder: Reminder) {
        store.mark(reminder.id, ReminderState.MISSED)
        calls.missed(reminder)
    }

    private companion object {
        const val EARLY_MILLIS = 60_000L
    }
}
