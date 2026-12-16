// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.capabilities.reminders

import android.content.Context
import android.icu.text.ListFormatter
import java.time.Instant
import java.time.ZonedDateTime
import org.prauga.assistant.capabilities.R
import org.prauga.assistant.context.Reminder
import org.prauga.assistant.context.ReminderState
import org.prauga.assistant.context.ReminderStore
import org.prauga.assistant.intent.IntentDescriptor
import org.prauga.assistant.intent.IntentHandler
import org.prauga.assistant.intent.IntentMatch
import org.prauga.assistant.intent.IntentOutcome
import org.prauga.assistant.intent.PatternMatcher
import org.prauga.assistant.intent.Utterance
import org.prauga.assistant.understanding.Lexicon

/** "What are my reminders": every reminder Veya keeps, soonest first. */
class RemindersCommand(
    private val context: Context,
    lexicon: Lexicon,
    private val store: ReminderStore,
    private val now: () -> ZonedDateTime = ZonedDateTime::now,
) : IntentHandler {
    override val descriptor =
        IntentDescriptor(ID, context.getString(R.string.command_reminder_list))

    private val matcher = PatternMatcher.from(ID, lexicon.phrases(ID))
    private val times = ReminderTimes(context)

    override fun match(utterance: Utterance): IntentMatch? = matcher.match(utterance)

    override fun closeness(utterance: Utterance): Float = matcher.closeness(utterance)

    override suspend fun execute(match: IntentMatch): IntentOutcome {
        val reminders = store.current.value
        if (reminders.isEmpty())
            return IntentOutcome.Reply(context.getString(R.string.reminders_none))
        val current = now()
        val items = reminders.map { describe(context, times, it, current) }
        val locale = context.resources.configuration.locales[0]
        return IntentOutcome.Reply(
            context.resources.getQuantityString(
                R.plurals.reminders_list,
                reminders.size,
                reminders.size,
                ListFormatter.getInstance(locale).format(items),
            ),
        )
    }

    companion object {
        const val ID = "reminder.list"

        /** "at 6:00 PM about the dentist", marked when the call was missed. */
        fun describe(
            context: Context,
            times: ReminderTimes,
            reminder: Reminder,
            now: ZonedDateTime,
        ): String {
            val time = times.phrase(Instant.ofEpochMilli(reminder.at).atZone(now.zone), now)
            val item =
                if (reminder.text.isEmpty()) time
                else context.getString(R.string.reminder_item, time, reminder.text)
            return if (reminder.state == ReminderState.MISSED)
                context.getString(R.string.reminder_item_missed, item)
            else item
        }
    }
}
