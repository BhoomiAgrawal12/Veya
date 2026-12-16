// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.capabilities.reminders

class FakeReminderAccess(
    var allowed: Set<ReminderAccess.Kind> = ReminderAccess.Kind.entries.toSet(),
    override var notifications: Boolean = true,
) : ReminderAccess {
    private val asked = HashSet<ReminderAccess.Kind>()
    val opened = ArrayList<ReminderAccess.Kind>()

    override fun allowed(kind: ReminderAccess.Kind): Boolean = kind in allowed

    override fun firstAsk(kind: ReminderAccess.Kind): Boolean = asked.add(kind)

    override fun open(kind: ReminderAccess.Kind): Boolean = opened.add(kind)
}
