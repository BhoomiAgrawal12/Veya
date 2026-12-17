// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.knows

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.prauga.pvot.designsystem.components.list.PvotListGroup
import com.prauga.pvot.designsystem.components.list.PvotListRow
import com.prauga.pvot.designsystem.theme.PvotSpacing
import org.prauga.assistant.R
import org.prauga.assistant.ui.GroupNote

/** Each request the user taught Veya, so one wrong pick can be forgotten on its own. */
@Composable
internal fun TaughtRequests(taught: List<TaughtShown>, ask: (Deletion) -> Unit) {
    val body = stringResource(R.string.knows_taught_forget_body)
    Column(verticalArrangement = Arrangement.spacedBy(PvotSpacing.S)) {
        PvotListGroup(title = stringResource(R.string.knows_taught_title)) {
            taught.forEach { request ->
                item {
                    val title = stringResource(R.string.knows_taught_forget_title, request.text)
                    PvotListRow(
                        title = request.text,
                        supportingText =
                            request.label?.let { stringResource(R.string.knows_taught_line, it) },
                        trailing = {
                            DeleteButton(request.text) {
                                ask(Deletion(title, body, KnowsEvent.ForgetTaught(request.text)))
                            }
                        },
                    )
                }
            }
        }
        GroupNote(stringResource(R.string.knows_taught_body))
    }
}
