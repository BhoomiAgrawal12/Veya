// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.capabilities.reminders

import android.content.Context
import androidx.annotation.StringRes
import org.prauga.assistant.capabilities.R
import org.prauga.assistant.intent.IntentDescriptor
import org.prauga.assistant.intent.IntentHandler
import org.prauga.assistant.intent.IntentMatch
import org.prauga.assistant.intent.IntentOutcome
import org.prauga.assistant.intent.Utterance

/**
 * Opens the settings page that lets reminder calls ring on the minute or cover the lock screen.
 * Only offered after setting a reminder, so it has no phrases and is never taught.
 */
class ReminderAccessCommand(private val context: Context, private val access: ReminderAccess) :
    IntentHandler {
    override val descriptor =
        IntentDescriptor(ID, context.getString(R.string.command_reminder_access), habit = false)

    override fun match(utterance: Utterance): IntentMatch? = null

    override fun teachable(): List<IntentMatch> = emptyList()

    override fun label(match: IntentMatch): String =
        kind(match)?.let { context.getString(label(it)) } ?: descriptor.displayName

    override suspend fun execute(match: IntentMatch): IntentOutcome {
        val kind =
            kind(match)
                ?: return IntentOutcome.Failed(
                    context.getString(R.string.reminder_access_unavailable),
                )
        return when {
            access.allowed(kind) ->
                IntentOutcome.Reply(context.getString(R.string.reminder_access_already))
            access.open(kind) ->
                IntentOutcome.Reply(context.getString(R.string.reminder_access_opened))
            else -> IntentOutcome.Failed(context.getString(R.string.reminder_access_unavailable))
        }
    }

    private fun kind(match: IntentMatch): ReminderAccess.Kind? =
        ReminderAccess.Kind.entries.firstOrNull { it.name == match.entities[KIND] }

    companion object {
        const val ID = "reminder.access"
        const val KIND = "kind"

        @StringRes
        fun label(kind: ReminderAccess.Kind): Int =
            when (kind) {
                ReminderAccess.Kind.EXACT -> R.string.reminder_access_exact
                ReminderAccess.Kind.FULL_SCREEN -> R.string.reminder_access_full_screen
            }
    }
}
