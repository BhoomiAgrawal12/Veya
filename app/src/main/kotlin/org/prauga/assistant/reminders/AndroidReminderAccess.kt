// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.reminders

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.edit
import org.prauga.assistant.capabilities.reminders.ReminderAccess
import org.prauga.assistant.platform.android.ActivityLauncher

/** Reads what Android allows reminder calls now; remembers which pages Veya already offered. */
class AndroidReminderAccess(
    private val context: Context,
    private val alarms: ReminderAlarms,
    private val calls: ReminderCalls,
) : ReminderAccess {
    private val preferences: SharedPreferences =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private val launcher = ActivityLauncher(context)

    override val notifications: Boolean
        get() = calls.allowed

    override fun allowed(kind: ReminderAccess.Kind): Boolean =
        when (kind) {
            ReminderAccess.Kind.EXACT -> alarms.exact
            ReminderAccess.Kind.FULL_SCREEN -> calls.fullScreen
        }

    @Synchronized
    override fun firstAsk(kind: ReminderAccess.Kind): Boolean {
        if (preferences.getBoolean(kind.name, false)) return false
        preferences.edit { putBoolean(kind.name, true) }
        return true
    }

    override fun open(kind: ReminderAccess.Kind): Boolean {
        val action =
            when (kind) {
                ReminderAccess.Kind.EXACT ->
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM
                    } else {
                        return false
                    }
                ReminderAccess.Kind.FULL_SCREEN ->
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT
                    } else {
                        return false
                    }
            }
        return launcher.launch(Intent(action, Uri.fromParts(PACKAGE, context.packageName, null)))
    }

    private companion object {
        /** Which settings pages were offered; never backed up, as the permissions aren't either. */
        const val FILE = "reminder_access"
        const val PACKAGE = "package"
    }
}
