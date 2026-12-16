// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.reminders

import android.content.Context
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import org.prauga.assistant.R
import org.prauga.assistant.capabilities.reminders.ReminderTimes
import org.prauga.assistant.context.Reminder

class ReminderCallText(
    private val context: Context,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) {
    private val times = ReminderTimes(context)

    fun reason(reminder: Reminder): String =
        if (reminder.text.isEmpty()) context.getString(R.string.reminder_call_reason_plain)
        else context.getString(R.string.reminder_call_reason, reminder.text)

    fun greeting(reminder: Reminder, now: ZonedDateTime): String =
        context.getString(R.string.reminder_call_greeting, times.clock(now), reason(reminder))

    fun clock(at: Long): String = times.clock(Instant.ofEpochMilli(at).atZone(zone()))

    fun again(at: Long, now: ZonedDateTime): String =
        context.getString(
            R.string.reminder_call_again,
            times.phrase(Instant.ofEpochMilli(at).atZone(now.zone), now),
        )

    fun done(): String = context.getString(R.string.reminder_call_done)

    fun unclear(): String = context.getString(R.string.reminder_call_unclear)
}
