// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.reminders

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.launch

/**
 * Sets the reminders' alarms again when Android drops or moves them: after a restart or an update,
 * when the clock or time zone changes, and when exact alarms are allowed again.
 */
class ReminderRestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action !in RESTORE) return
        val dependencies =
            EntryPointAccessors.fromApplication(context, ReminderReceiver.Dependencies::class.java)
        val reminders = dependencies.reminders()
        val pending = goAsync()
        dependencies.scope().launch {
            try {
                reminders.restore(rebooted = action == Intent.ACTION_BOOT_COMPLETED)
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val RESTORE =
            setOf(
                Intent.ACTION_BOOT_COMPLETED,
                Intent.ACTION_MY_PACKAGE_REPLACED,
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED,
                AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
            )
    }
}
