// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.capabilities.reminders

import android.content.Context
import android.text.format.DateFormat
import android.text.format.DateUtils
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.util.Date
import org.prauga.assistant.capabilities.R

/** How a reminder's time is said: "at 6:00 PM", "tomorrow at 9:00 AM", "on Friday at 7:00 PM". */
class ReminderTimes(private val context: Context) {
    fun clock(at: ZonedDateTime): String =
        DateFormat.getTimeFormat(context).format(Date.from(at.toInstant()))

    fun phrase(at: ZonedDateTime, now: ZonedDateTime): String {
        val days = ChronoUnit.DAYS.between(now.toLocalDate(), at.toLocalDate())
        val clock = clock(at)
        return when {
            days <= 0 -> context.getString(R.string.reminder_at_today, clock)
            days == 1L -> context.getString(R.string.reminder_at_tomorrow, clock)
            days < WEEK ->
                context.getString(
                    R.string.reminder_at_day,
                    day(at, DateUtils.FORMAT_SHOW_WEEKDAY),
                    clock,
                )
            else ->
                context.getString(
                    R.string.reminder_at_day,
                    day(at, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_NO_YEAR),
                    clock,
                )
        }
    }

    private fun day(at: ZonedDateTime, flags: Int): String =
        DateUtils.formatDateTime(context, at.toInstant().toEpochMilli(), flags)

    private companion object {
        const val WEEK = 7L
    }
}
