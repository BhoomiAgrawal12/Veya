// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.capabilities.reminders

import android.content.Context
import java.time.ZonedDateTime
import org.prauga.assistant.capabilities.R
import org.prauga.assistant.context.Reminder
import org.prauga.assistant.context.ReminderStore
import org.prauga.assistant.intent.IntentDescriptor
import org.prauga.assistant.intent.IntentHandler
import org.prauga.assistant.intent.IntentMatch
import org.prauga.assistant.intent.IntentOption
import org.prauga.assistant.intent.IntentOutcome
import org.prauga.assistant.intent.PatternMatcher
import org.prauga.assistant.intent.Utterance
import org.prauga.assistant.understanding.Lexicon

/**
 * "Cancel the dentist reminder": the reminder whose words hold every word the user named; asks
 * which when several do, and cancels them all when asked to.
 */
class CancelReminderCommand(
    private val context: Context,
    lexicon: Lexicon,
    private val store: ReminderStore,
    private val now: () -> ZonedDateTime = ZonedDateTime::now,
) : IntentHandler {
    override val descriptor =
        IntentDescriptor(ID, context.getString(R.string.command_reminder_cancel), habit = false)

    private val matcher = PatternMatcher.from(ID, lexicon.phrases(ID))
    private val noise = lexicon.table(NOT_TOPIC)
    private val all = lexicon.table(ALL)
    private val times = ReminderTimes(context)

    override fun match(utterance: Utterance): IntentMatch? {
        val found = matcher.match(utterance) ?: return null
        val subject = found.entities[SUBJECT] ?: return found
        return found.copy(entities = found.entities + (SUBJECT to utterance.typed(subject)))
    }

    override fun closeness(utterance: Utterance): Float = matcher.closeness(utterance)

    override suspend fun execute(match: IntentMatch): IntentOutcome {
        val reminders = store.current.value
        val current = now()
        match.entities[ID_ENTITY]?.toLongOrNull()?.let { id ->
            val reminder =
                reminders.firstOrNull { it.id == id }
                    ?: return IntentOutcome.Failed(context.getString(R.string.reminder_cancel_none))
            return cancel(listOf(reminder), current)
        }
        if (reminders.isEmpty())
            return IntentOutcome.Reply(context.getString(R.string.reminders_none))
        val subject =
            match.entities[SUBJECT]?.lowercase()?.split(SPACES)?.filter { it.isNotEmpty() }
        if (subject != null && all.at(subject, 0)?.consumed == subject.size)
            return cancel(reminders, current)
        val named = subject?.filter { it !in noise }.orEmpty()
        val found = reminders.filter { reminder -> named.all { it in words(reminder.text) } }
        return when (found.size) {
            0 -> IntentOutcome.Failed(context.getString(R.string.reminder_cancel_none))
            1 -> cancel(found, current)
            else ->
                IntentOutcome.Choices(
                    context.resources.getQuantityString(
                        R.plurals.reminders_match,
                        found.size,
                        found.size,
                    ),
                    context.getString(R.string.reminder_cancel_which),
                    found.map { reminder ->
                        IntentOption(
                            RemindersCommand.describe(context, times, reminder, current),
                            ID,
                            mapOf(ID_ENTITY to reminder.id.toString()),
                        )
                    },
                )
        }
    }

    private suspend fun cancel(reminders: List<Reminder>, current: ZonedDateTime): IntentOutcome {
        reminders.forEach { store.remove(it.id) }
        val single = reminders.singleOrNull()
        return IntentOutcome.Reply(
            if (single != null) {
                context.getString(
                    R.string.reminder_cancelled,
                    RemindersCommand.describe(context, times, single, current),
                )
            } else {
                context.resources.getQuantityString(
                    R.plurals.reminders_cancelled,
                    reminders.size,
                    reminders.size,
                )
            },
        )
    }

    private fun words(text: String): Set<String> = text.lowercase().split(SPACES).toSet()

    companion object {
        const val ID = "reminder.cancel"
        private const val SUBJECT = "subject"
        private const val ID_ENTITY = "reminder"
        private const val NOT_TOPIC = "reminder.not.topic"
        private const val ALL = "reminder.all"
        private val SPACES = Regex("[\\s,.!?]+")
    }
}
