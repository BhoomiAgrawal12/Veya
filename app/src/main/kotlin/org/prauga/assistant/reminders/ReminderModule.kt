// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.reminders

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import org.prauga.assistant.capabilities.reminders.ReminderAccess
import org.prauga.assistant.capabilities.reminders.ReminderCallReplies
import org.prauga.assistant.context.ReminderStore
import org.prauga.assistant.memory.MemoryEngine
import org.prauga.assistant.understanding.Lexicon

@Module
@InstallIn(SingletonComponent::class)
object ReminderModule {
    @Provides
    @Singleton
    fun alarms(@ApplicationContext context: Context): ReminderAlarms = ReminderAlarms(context)

    @Provides
    @Singleton
    fun callText(@ApplicationContext context: Context): ReminderCallText = ReminderCallText(context)

    @Provides
    @Singleton
    fun calls(@ApplicationContext context: Context, text: ReminderCallText): ReminderCalls =
        ReminderCalls(context, text)

    @Provides
    @Singleton
    fun scheduled(
        memory: MemoryEngine,
        alarms: ReminderAlarms,
        calls: ReminderCalls,
    ): ScheduledReminders = ScheduledReminders(memory.reminders, alarms, calls)

    @Provides fun store(reminders: ScheduledReminders): ReminderStore = reminders

    @Provides
    @Singleton
    fun access(
        @ApplicationContext context: Context,
        alarms: ReminderAlarms,
        calls: ReminderCalls,
    ): ReminderAccess = AndroidReminderAccess(context, alarms, calls)

    @Provides
    @Singleton
    fun replies(@ApplicationContext context: Context): ReminderCallReplies {
        val locales = context.resources.configuration.locales
        return ReminderCallReplies(Lexicon.load((0 until locales.size()).map { locales[it] }))
    }
}
