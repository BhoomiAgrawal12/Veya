// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.memory

import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.prauga.assistant.context.Reminder
import org.prauga.assistant.context.ReminderState
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RoomReminderStoreTest {
    private val memory = MemoryEngine.inMemory(ApplicationProvider.getApplicationContext())
    private val store = memory.reminders

    @After
    fun close() {
        memory.close()
    }

    @Test
    fun keepsRemindersSoonestFirstWithTheTextTrimmed() = runTest {
        val later = store.add(2_000, " to call mom ")
        val sooner = store.add(1_000, "about the dentist")
        assertEquals(
            listOf(
                Reminder(sooner.id, 1_000, "about the dentist"),
                Reminder(later.id, 2_000, "to call mom"),
            ),
            store.current.value,
        )
    }

    @Test
    fun movingWaitsAgainAndMarkingKeepsTheTime() = runTest {
        val reminder = store.add(1_000, "about the oven")
        store.mark(reminder.id, ReminderState.MISSED)
        assertEquals(ReminderState.MISSED, store.current.value.single().state)
        assertEquals(
            Reminder(reminder.id, 5_000, "about the oven"),
            store.move(reminder.id, 5_000),
        )
        assertNull(store.move(reminder.id + 1, 5_000))
    }

    @Test
    fun survivesAReloadAndGoesWhenRemovedOrCleared() = runTest {
        val first = store.add(1_000, "about the dentist")
        store.add(2_000, "")
        val reopened = MemoryEngineAccess.reminders(memory)
        reopened.load()
        assertEquals(store.current.value, reopened.current.value)
        store.remove(first.id)
        assertEquals(listOf(""), store.current.value.map { it.text })
        store.clear()
        assertTrue(store.current.value.isEmpty())
    }
}
