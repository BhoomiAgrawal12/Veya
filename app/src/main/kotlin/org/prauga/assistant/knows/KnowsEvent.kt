// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.knows

sealed interface KnowsEvent {
    data class ForgetApp(val packageName: String) : KnowsEvent

    data object DeleteHistory : KnowsEvent

    data object DeleteMyInformation : KnowsEvent

    data object ResetPreferredApps : KnowsEvent

    data object ForgetLearned : KnowsEvent

    /** Forgets what the user taught for one request, by its [text]. */
    data class ForgetTaught(val text: String) : KnowsEvent

    data object ForgetHabits : KnowsEvent

    data class DeleteReminder(val id: Long) : KnowsEvent
}

/** Something kept that the user asked to delete, waiting for them to confirm. */
internal class Deletion(val title: String, val body: String, val event: KnowsEvent)
