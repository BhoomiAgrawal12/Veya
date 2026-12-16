// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.capabilities.reminders

/** What Android lets Veya do to ring on time, and the settings pages that change it. */
interface ReminderAccess {
    enum class Kind {
        EXACT,
        FULL_SCREEN,
    }

    /** Whether a call can be shown at all; false when the user turned notifications off. */
    val notifications: Boolean

    fun allowed(kind: Kind): Boolean

    /** True the first time [kind] is asked about, false ever after, so the user is asked once. */
    fun firstAsk(kind: Kind): Boolean

    /** Opens the settings page that allows [kind]; false when the phone has none. */
    fun open(kind: Kind): Boolean
}
