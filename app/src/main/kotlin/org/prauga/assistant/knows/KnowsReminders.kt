// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.knows

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.prauga.pvot.designsystem.components.list.PvotListGroup
import com.prauga.pvot.designsystem.components.list.PvotListRow
import com.prauga.pvot.designsystem.theme.PvotSpacing
import org.prauga.assistant.R
import org.prauga.assistant.context.Reminder
import org.prauga.assistant.context.ReminderState
import org.prauga.assistant.ui.GroupNote

@Composable
internal fun Reminders(
    reminders: List<Reminder>,
    ask: (title: String, body: String, event: KnowsEvent) -> Unit,
) {
    val title = stringResource(R.string.knows_reminders_title)
    val context = LocalContext.current
    val body = stringResource(R.string.knows_reminder_delete_body)
    Column(verticalArrangement = Arrangement.spacedBy(PvotSpacing.S)) {
        if (reminders.isEmpty()) {
            Empty(title, stringResource(R.string.knows_reminders_none))
            return@Column
        }
        PvotListGroup(title = title) {
            reminders.forEach { reminder ->
                item {
                    val time = DateUtils.formatDateTime(context, reminder.at, REMINDER_TIME)
                    val line =
                        if (reminder.text.isEmpty()) stringResource(R.string.knows_reminder_plain)
                        else stringResource(R.string.knows_reminder_line, reminder.text)
                    val delete = stringResource(R.string.knows_delete_title, time)
                    PvotListRow(
                        title = { Text(time) },
                        supportingText = {
                            Text(
                                if (reminder.state == ReminderState.MISSED) {
                                    stringResource(R.string.knows_reminder_missed, line)
                                } else {
                                    line
                                },
                            )
                        },
                        trailing = {
                            DeleteButton(time) {
                                ask(delete, body, KnowsEvent.DeleteReminder(reminder.id))
                            }
                        },
                    )
                }
            }
        }
        GroupNote(stringResource(R.string.knows_reminders_body))
    }
}

private const val REMINDER_TIME =
    DateUtils.FORMAT_SHOW_WEEKDAY or
        DateUtils.FORMAT_ABBREV_WEEKDAY or
        DateUtils.FORMAT_SHOW_DATE or
        DateUtils.FORMAT_ABBREV_MONTH or
        DateUtils.FORMAT_SHOW_TIME
