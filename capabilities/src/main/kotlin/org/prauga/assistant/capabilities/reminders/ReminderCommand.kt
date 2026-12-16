// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.capabilities.reminders

import android.Manifest
import android.content.Context
import android.os.Build
import java.time.Instant
import java.time.ZonedDateTime
import org.prauga.assistant.capabilities.R
import org.prauga.assistant.context.Reminder
import org.prauga.assistant.context.ReminderStore
import org.prauga.assistant.intent.IntentDescriptor
import org.prauga.assistant.intent.IntentHandler
import org.prauga.assistant.intent.IntentMatch
import org.prauga.assistant.intent.IntentOption
import org.prauga.assistant.intent.IntentOutcome
import org.prauga.assistant.intent.IntentParameter
import org.prauga.assistant.intent.PatternMatcher
import org.prauga.assistant.intent.Utterance
import org.prauga.assistant.understanding.Lexicon

/**
 * "Call me at 6 to remind me about the dentist": keeps the reminder on the phone, where Veya rings
 * at its time. Said again right after with only the time changed ("make it 7"), it moves the
 * reminder it just set instead of adding a second.
 */
class ReminderCommand(
    private val context: Context,
    lexicon: Lexicon,
    private val store: ReminderStore,
    private val access: ReminderAccess,
    private val now: () -> ZonedDateTime = ZonedDateTime::now,
    private val sdkInt: Int = Build.VERSION.SDK_INT,
) : IntentHandler {
    override val descriptor =
        IntentDescriptor(
            ID,
            context.getString(R.string.command_reminder_set),
            parameters =
                listOf(
                    IntentParameter(
                        WHEN,
                        required = true,
                        context.getString(R.string.reminder_when_question),
                    ),
                    IntentParameter(
                        ABOUT,
                        required = false,
                        context.getString(R.string.reminder_about_question),
                        verbatim = true,
                    ),
                ),
            requiredPermissions =
                if (sdkInt >= Build.VERSION_CODES.TIRAMISU)
                    setOf(Manifest.permission.POST_NOTIFICATIONS)
                else emptySet(),
            habit = false,
        )

    private val matcher = PatternMatcher.from(ID, lexicon.phrases(ID))
    private val words = ReminderWords(lexicon)
    private val times = ReminderTimes(context)
    private val parameters = descriptor.parameters.associateBy { it.name }

    private class Set(val id: Long, val text: String, val at: Long, val setAt: Long)

    @Volatile private var last: Set? = null

    override fun match(utterance: Utterance): IntentMatch? {
        val found = matcher.match(utterance) ?: return null
        val subject =
            found.entities[SUBJECT]?.let(utterance::typed)
                ?: return found.copy(entities = emptyMap())
        val split = words.split(subject, now())
        val entities = buildMap {
            split.said?.let { put(WHEN, it) }
            put(ABOUT, split.topic)
        }
        return found.copy(entities = entities)
    }

    override fun closeness(utterance: Utterance): Float = matcher.closeness(utterance)

    override fun missing(match: IntentMatch): IntentParameter? {
        if (ABOUT in match.entities) return null
        val said = match.entities[WHEN] ?: return null
        return parameters[ABOUT].takeIf { words.split(said, now()).topic.isEmpty() }
    }

    override fun reads(match: IntentMatch): Boolean =
        match.entities[WHEN]?.let { words.split(it, now()).time } != null

    override suspend fun execute(match: IntentMatch): IntentOutcome {
        val current = now()
        val split = match.entities[WHEN]?.let { words.split(it, current) }
        val at =
            split?.time?.at
                ?: return IntentOutcome.Failed(context.getString(R.string.reminder_unclear))
        if (!at.isAfter(current))
            return IntentOutcome.Failed(context.getString(R.string.reminder_past))
        val text = text(match.entities[ABOUT]?.takeIf { it.isNotBlank() } ?: split.topic)
        val millis = at.toInstant().toEpochMilli()
        val previous = last?.takeIf { it.text == text && it.at != millis && justSet(it, current) }
        val reminder = previous?.let { store.move(it.id, millis) } ?: store.add(millis, text)
        last = Set(reminder.id, reminder.text, reminder.at, current.toInstant().toEpochMilli())
        return reply(reminder, current, moved = previous != null)
    }

    private fun justSet(set: Set, current: ZonedDateTime): Boolean =
        current.toInstant().toEpochMilli() - set.setAt <= FOLLOW_UP_MILLIS &&
            store.current.value.any { it.id == set.id }

    private fun text(said: String): String {
        val topic = words.topic(said)
        return when {
            topic.text.isEmpty() -> ""
            topic.linked -> topic.text
            else -> context.getString(R.string.reminder_about, topic.text)
        }
    }

    private fun reply(reminder: Reminder, current: ZonedDateTime, moved: Boolean): IntentOutcome {
        val promise = promise(context, times, reminder, current)
        val text =
            listOfNotNull(
                    if (moved) context.getString(R.string.reminder_moved, promise) else promise,
                    context.getString(R.string.reminder_silent).takeUnless { access.notifications },
                    context.getString(R.string.reminder_inexact).takeUnless {
                        access.allowed(ReminderAccess.Kind.EXACT)
                    },
                )
                .joinToString(" ")
        val options =
            ReminderAccess.Kind.entries
                .filter { !access.allowed(it) && access.firstAsk(it) }
                .map { kind ->
                    IntentOption(
                        context.getString(ReminderAccessCommand.label(kind)),
                        ReminderAccessCommand.ID,
                        mapOf(ReminderAccessCommand.KIND to kind.name),
                    )
                }
        return if (options.isEmpty()) IntentOutcome.Reply(text)
        else
            IntentOutcome.Choices(
                text,
                context.getString(R.string.reminder_access_question),
                options,
            )
    }

    companion object {
        const val ID = "reminder.set"
        private const val SUBJECT = "subject"
        private const val WHEN = "when"
        private const val ABOUT = "about"

        // As long as Veya takes "make it 7" to change the last action.
        private const val FOLLOW_UP_MILLIS = 120_000L

        /** "I'll call you at 6:00 PM to remind you about the dentist." */
        fun promise(
            context: Context,
            times: ReminderTimes,
            reminder: Reminder,
            now: ZonedDateTime,
        ): String {
            val at = Instant.ofEpochMilli(reminder.at).atZone(now.zone)
            val time = times.phrase(at, now)
            return if (reminder.text.isEmpty()) context.getString(R.string.reminder_set_plain, time)
            else context.getString(R.string.reminder_set, time, reminder.text)
        }
    }
}
