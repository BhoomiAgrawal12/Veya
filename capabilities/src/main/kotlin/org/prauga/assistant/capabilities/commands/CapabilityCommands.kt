// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.capabilities.commands

import android.content.Context
import java.time.ZonedDateTime
import org.prauga.assistant.capabilities.Capability
import org.prauga.assistant.capabilities.reminders.CancelReminderCommand
import org.prauga.assistant.capabilities.reminders.ReminderAccess
import org.prauga.assistant.capabilities.reminders.ReminderAccessCommand
import org.prauga.assistant.capabilities.reminders.ReminderCommand
import org.prauga.assistant.capabilities.reminders.RemindersCommand
import org.prauga.assistant.context.MyInformationStore
import org.prauga.assistant.context.ReminderStore
import org.prauga.assistant.intent.IntentHandler
import org.prauga.assistant.understanding.Lexicon
import org.prauga.assistant.understanding.Writer

object CapabilityCommands {
    fun create(
        context: Context,
        lexicon: Lexicon,
        now: () -> ZonedDateTime = ZonedDateTime::now,
        contacts: ContactDirectory = AndroidContacts(context),
        emails: EmailDirectory = AndroidContacts(context),
        writer: Writer = Writer.None,
        preferred: (Capability) -> String? = { null },
        myInformation: MyInformationStore? = null,
        reminders: ReminderStore? = null,
        reminderAccess: ReminderAccess? = null,
    ): List<IntentHandler> {
        val router = AppRouter(context, preferred)
        val relations = myInformation?.let { SavedRelations(it.current::value, lexicon) }
        val people = ContactCommand.both(context, router, lexicon, contacts, relations)
        val texting = people.first { it.descriptor.id == ContactCommand.TEXT_ID }
        val numbers = TextCommand(context, router, lexicon)
        return listOf(
            TimerCommand(context, router, lexicon),
            AlarmCommand(context, router, lexicon, now),
            ShowAlarmsCommand(context, router, lexicon),
            MapCommand(context, router, lexicon, relations),
            WebSearchCommand(context, router, lexicon),
            PlayCommand(context, router, lexicon),
            LinkCommand(context, router, lexicon),
            EventCommand(context, router, lexicon, now),
            CallCommand(context, router, lexicon),
            numbers,
        ) +
            CaptureCommand.all(context, router, lexicon) +
            people +
            DraftMessageCommand(context, lexicon, texting, numbers) +
            EmailCommand.both(context, router, lexicon, emails, writer, relations) +
            myInformation?.let { MyInformationCommand.all(context, lexicon, it) }.orEmpty() +
            reminderCommands(context, lexicon, now, reminders, reminderAccess)
    }

    private fun reminderCommands(
        context: Context,
        lexicon: Lexicon,
        now: () -> ZonedDateTime,
        store: ReminderStore?,
        access: ReminderAccess?,
    ): List<IntentHandler> {
        if (store == null || access == null) return emptyList()
        return listOf(
            ReminderCommand(context, lexicon, store, access, now),
            RemindersCommand(context, lexicon, store, now),
            CancelReminderCommand(context, lexicon, store, now),
            ReminderAccessCommand(context, access),
        )
    }
}
