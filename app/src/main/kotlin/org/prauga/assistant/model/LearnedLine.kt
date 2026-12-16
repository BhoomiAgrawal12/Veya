// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.model

import android.text.format.DateUtils
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import org.prauga.assistant.R
import org.prauga.assistant.understanding.model.Learning

/** When Veya last learned the user's phrasings, and from how many of their choices. */
@Composable
internal fun learnedLine(learning: Learning): String {
    val day =
        DateUtils.formatDateTime(
            LocalContext.current,
            learning.learnedAt,
            DateUtils.FORMAT_SHOW_DATE,
        )
    return pluralStringResource(R.plurals.learned_from, learning.examples, day, learning.examples)
}
