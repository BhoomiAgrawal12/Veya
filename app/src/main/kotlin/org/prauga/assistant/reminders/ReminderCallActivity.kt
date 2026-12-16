// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.reminders

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prauga.pvot.designsystem.platform.PvotBaseActivity
import com.prauga.pvot.designsystem.theme.PvotAppTheme
import dagger.hilt.android.AndroidEntryPoint

/**
 * The reminder call, shown over the lock screen. It shows only the reminder and takes only snooze,
 * a later time or done, so nothing here unlocks the phone or opens the rest of Veya.
 */
@AndroidEntryPoint
class ReminderCallActivity : PvotBaseActivity() {
    private val viewModel: ReminderCallViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        show(intent)
        setPvotContent {
            PvotAppTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                LaunchedEffect(state.stage) {
                    if (state.stage == ReminderCallUiState.Stage.ENDED) finish()
                }
                ReminderCallScreen(state, viewModel::onEvent)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        show(intent)
    }

    override fun onDestroy() {
        if (isFinishing) viewModel.left()
        super.onDestroy()
    }

    private fun show(intent: Intent) {
        val id = ReminderReceiver.id(intent) ?: return finish()
        val microphone =
            ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        viewModel.onEvent(ReminderCallEvent.Show(id, intent.action != ACTION_RING, microphone))
    }

    companion object {
        const val ACTION_RING = "org.prauga.assistant.reminder.SHOW_CALL"
        const val ACTION_ANSWER = "org.prauga.assistant.reminder.ANSWER"
        const val ACTION_OPEN = "org.prauga.assistant.reminder.OPEN"

        fun pending(context: Context, action: String, id: Long): PendingIntent =
            PendingIntent.getActivity(
                context,
                0,
                Intent(context, ReminderCallActivity::class.java)
                    .setAction(action)
                    .setData(ReminderReceiver.data(id))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
    }
}
