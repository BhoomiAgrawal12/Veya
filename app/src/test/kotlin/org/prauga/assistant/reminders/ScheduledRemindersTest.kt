// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.prauga.assistant.context.ReminderState
import org.prauga.assistant.memory.MemoryEngine
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ScheduledRemindersTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val memory = MemoryEngine.create(context)
    private var now = 1_000_000L
    private val reminders =
        ScheduledReminders(
            memory.reminders,
            ReminderAlarms(context),
            ReminderCalls(context, ReminderCallText(context)),
        ) {
            now
        }
    private val alarms = shadowOf(context.getSystemService(AlarmManager::class.java))
    private val notifications = shadowOf(context.getSystemService(NotificationManager::class.java))

    @Before
    fun allow() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    @After
    fun close() {
        memory.close()
        context.deleteDatabase(MemoryEngine.DATABASE)
    }

    private fun call(id: Long): Notification? = notifications.getNotification(CALL, id.toInt())

    private fun missed(id: Long): Notification? = notifications.getNotification(MISSED, id.toInt())

    @Test
    fun aNewReminderSetsAnAlarmClockAtItsTime() = runTest {
        reminders.add(now + HOUR, "about the dentist")
        val alarm = alarms.scheduledAlarms.single()
        assertEquals(now + HOUR, alarm.triggerAtMs)
        assertNotNull(alarm.alarmClockInfo)
    }

    @Test
    fun withoutExactAlarmsTheReminderStillRingsWhenAndroidAllows() = runTest {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        reminders.add(now + HOUR, "about the dentist")
        val alarm = alarms.scheduledAlarms.single()
        assertEquals(now + HOUR, alarm.triggerAtMs)
        assertNull(alarm.alarmClockInfo)
        assertTrue(alarm.isAllowWhileIdle)
    }

    @Test
    fun itsTimeRingsLikeACallUntilAnsweredOrMissed() = runTest {
        val reminder = reminders.add(now, "about the dentist")
        assertTrue(reminders.ring(reminder.id))
        assertEquals(ReminderState.RINGING, reminders.find(reminder.id)?.state)
        val ringing = requireNotNull(call(reminder.id))
        assertEquals(NotificationCompat.CATEGORY_ALARM, ringing.category)
        assertNotNull(ringing.fullScreenIntent)
        assertTrue(ringing.flags and Notification.FLAG_INSISTENT != 0)
        assertEquals(
            "android.app.Notification\$CallStyle",
            ringing.extras.getString(NotificationCompat.EXTRA_TEMPLATE),
        )
        assertEquals(
            "You wanted me to remind you about the dentist.",
            ringing.extras.getString(Notification.EXTRA_TEXT),
        )
        assertEquals(Notification.VISIBILITY_PRIVATE, ringing.visibility)
        assertTrue(alarms.scheduledAlarms.any { it.triggerAtMs == now + ReminderCalls.RING_MILLIS })

        reminders.miss(reminder.id)
        assertNull(call(reminder.id))
        assertNotNull(missed(reminder.id))
        assertEquals(ReminderState.MISSED, reminders.find(reminder.id)?.state)

        assertEquals(reminder, reminders.answer(reminder.id)?.copy(state = ReminderState.WAITING))
        assertNull(missed(reminder.id))
        assertEquals(ReminderState.ANSWERED, reminders.find(reminder.id)?.state)
    }

    @Test
    fun aMovedReminderWaitsForItsNewTime() = runTest {
        val reminder = reminders.add(now, "about the oven")
        reminders.move(reminder.id, now + HOUR)
        assertFalse(reminders.ring(reminder.id))
        assertNull(call(reminder.id))
        assertEquals(now + HOUR, alarms.scheduledAlarms.single().triggerAtMs)
    }

    @Test
    fun withoutNotificationsTheCallIsMissed() = runTest {
        shadowOf(context).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val reminder = reminders.add(now, "about the oven")
        assertFalse(reminders.ring(reminder.id))
        assertEquals(ReminderState.MISSED, reminders.find(reminder.id)?.state)
    }

    @Test
    fun removingCancelsTheAlarm() = runTest {
        val reminder = reminders.add(now + HOUR, "about the dentist")
        reminders.remove(reminder.id)
        assertTrue(alarms.scheduledAlarms.isEmpty())
        assertTrue(reminders.current.value.isEmpty())
    }

    @Test
    fun aRestartSetsAlarmsAgainAndTurnsPassedOnesIntoMissedCalls() = runTest {
        val later = reminders.add(now + HOUR, "about the dentist")
        val passed = reminders.add(now + MINUTE, "about the oven")
        val heard = reminders.add(now + MINUTE, "to call mom")
        reminders.answer(heard.id)
        now += 2 * MINUTE
        reminders.restore(rebooted = true)
        assertTrue(alarms.scheduledAlarms.any { it.triggerAtMs == later.at })
        assertEquals(ReminderState.MISSED, reminders.find(passed.id)?.state)
        assertNotNull(missed(passed.id))
        assertNull(reminders.find(heard.id))
        assertEquals(ReminderState.WAITING, reminders.find(later.id)?.state)
    }

    private companion object {
        const val MINUTE = 60_000L
        const val HOUR = 60 * MINUTE
        const val CALL = "reminder_call"
        const val MISSED = "reminder_missed"
    }
}
