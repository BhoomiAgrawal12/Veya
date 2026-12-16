// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import org.prauga.assistant.MainActivity
import org.prauga.assistant.context.Reminder
import timber.log.Timber

/**
 * Wakes Veya at a reminder's time. With exact alarms allowed it rings on the minute, also in
 * battery saving; without, Android may hold the alarm back a few minutes.
 */
class ReminderAlarms(private val context: Context) {
    private val manager: AlarmManager =
        requireNotNull(context.getSystemService(AlarmManager::class.java))

    val exact: Boolean
        get() = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()

    fun schedule(reminder: Reminder) {
        val ring = operation(ReminderReceiver.ACTION_RING, reminder.id)
        if (exact) {
            try {
                manager.setAlarmClock(AlarmManager.AlarmClockInfo(reminder.at, open()), ring)
                return
            } catch (e: SecurityException) {
                Timber.w(e, "Exact alarms were withdrawn; ringing when Android allows")
            }
        }
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.at, ring)
    }

    /** Ends an unanswered call at [at]. */
    fun hangUp(id: Long, at: Long) {
        val timeout = operation(ReminderReceiver.ACTION_TIMEOUT, id)
        if (exact) {
            try {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, timeout)
                return
            } catch (e: SecurityException) {
                Timber.w(e, "Exact alarms were withdrawn; hanging up when Android allows")
            }
        }
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, timeout)
    }

    fun cancelHangUp(id: Long) {
        manager.cancel(operation(ReminderReceiver.ACTION_TIMEOUT, id))
    }

    fun cancel(id: Long) {
        manager.cancel(operation(ReminderReceiver.ACTION_RING, id))
        cancelHangUp(id)
    }

    private fun operation(action: String, id: Long): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            0,
            ReminderReceiver.intent(context, action, id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private fun open(): PendingIntent =
        PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
}
