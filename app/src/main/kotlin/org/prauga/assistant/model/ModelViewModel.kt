// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.model

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import org.prauga.assistant.LearnedCorrections
import org.prauga.assistant.understanding.model.Learning

@HiltViewModel
class ModelViewModel
@Inject
constructor(
    private val library: ModelLibrary,
    private val corrections: LearnedCorrections,
    private val learningSettings: LearningSettings,
) : ViewModel() {
    val state: StateFlow<ModelUiState> =
        library.state.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            ModelUiState(),
        )

    /** How many requests Veya learned from the user's corrections. */
    val learned: StateFlow<Int> = corrections.learned

    val learning: StateFlow<Learning?> = corrections.learning

    val learnsFromChoices: StateFlow<Boolean> = learningSettings.fromChoices

    fun onEvent(event: ModelEvent) {
        when (event) {
            is ModelEvent.Import -> library.import(event.uri)
            is ModelEvent.Remove -> library.remove(event.id)
            ModelEvent.DismissOutcome -> library.dismissOutcome()
            ModelEvent.Check -> library.check()
            ModelEvent.ForgetCorrections -> corrections.forget()
            is ModelEvent.LearnFromChoices -> learningSettings.setFromChoices(event.enabled)
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
