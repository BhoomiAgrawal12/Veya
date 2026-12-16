// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.prauga.assistant.ApplicationScope

/**
 * Veya's own alarms and the Decline button; not exported, so only Veya's PendingIntents reach it.
 */
class ReminderReceiver : BroadcastReceiver() {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun reminders(): ScheduledReminders

        @ApplicationScope fun scope(): CoroutineScope
    }

    override fun onReceive(context: Context, intent: Intent) {
        val id = id(intent) ?: return
        val action = intent.action
        if (action !in ACTIONS) return
        val dependencies = EntryPointAccessors.fromApplication(context, Dependencies::class.java)
        val reminders = dependencies.reminders()
        val pending = goAsync()
        dependencies.scope().launch {
            try {
                when (action) {
                    ACTION_RING -> reminders.ring(id)
                    ACTION_TIMEOUT,
                    ACTION_DECLINE -> reminders.miss(id)
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_RING = "org.prauga.assistant.reminder.RING"
        const val ACTION_TIMEOUT = "org.prauga.assistant.reminder.TIMEOUT"
        const val ACTION_DECLINE = "org.prauga.assistant.reminder.DECLINE"
        private val ACTIONS = setOf(ACTION_RING, ACTION_TIMEOUT, ACTION_DECLINE)
        private const val SCHEME = "reminder"

        fun intent(context: Context, action: String, id: Long): Intent =
            Intent(context, ReminderReceiver::class.java).setAction(action).setData(data(id))

        /** One PendingIntent per reminder and action, told apart by their data. */
        fun data(id: Long): Uri = Uri.fromParts(SCHEME, id.toString(), null)

        fun id(intent: Intent): Long? =
            intent.data?.takeIf { it.scheme == SCHEME }?.schemeSpecificPart?.toLongOrNull()
    }
}
