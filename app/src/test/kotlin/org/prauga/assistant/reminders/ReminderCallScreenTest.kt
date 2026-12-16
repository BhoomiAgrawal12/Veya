// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.reminders

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.prauga.pvot.designsystem.theme.PvotAppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "w360dp-h640dp")
class ReminderCallScreenTest {
    @get:Rule val compose = createComposeRule()

    private val events = ArrayList<ReminderCallEvent>()

    private fun show(state: ReminderCallUiState) = compose.setContent {
        PvotAppTheme { ReminderCallScreen(state, onEvent = { events += it }) }
    }

    private val reminder =
        ReminderCallUiState(
            reason = "You wanted me to remind you about the dentist.",
            time = "6:00 PM",
            voice = true,
        )

    @Test
    fun aRingingCallCanBeAnsweredOrDeclined() {
        show(reminder.copy(stage = ReminderCallUiState.Stage.RINGING))
        compose.onNodeWithText("Veya is calling").assertIsDisplayed()
        compose.onNodeWithText("Decline").performClick()
        compose.onNodeWithText("Answer").performClick()
        assertEquals(listOf(ReminderCallEvent.Decline, ReminderCallEvent.Answer), events)
    }

    @Test
    fun anAnsweredCallShowsTheReminderAndWorksWithoutSpeaking() {
        show(reminder.copy(stage = ReminderCallUiState.Stage.TALKING))
        compose.onNodeWithText("You wanted me to remind you about the dentist.").assertIsDisplayed()
        compose.onNodeWithText("Set for 6:00 PM").assertIsDisplayed()
        compose.onNodeWithText("Snooze 10 min").performClick()
        compose.onNodeWithContentDescription("Speak").performClick()
        compose.onNodeWithText("Done").performClick()
        assertEquals(
            listOf(ReminderCallEvent.Snooze, ReminderCallEvent.Listen, ReminderCallEvent.Done),
            events,
        )
    }

    @Test
    fun anUnclearAnswerSaysWhatACallTakes() {
        show(
            reminder.copy(stage = ReminderCallUiState.Stage.TALKING, unclear = true, voice = false),
        )
        compose.onNodeWithText("Say “snooze”, “call me at 7” or “done”.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Speak").assertDoesNotExist()
    }
}
