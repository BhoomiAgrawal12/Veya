// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.model

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class LearningSettings(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(context.getSharedPreferences(FILE, Context.MODE_PRIVATE))

    private val state = MutableStateFlow(preferences.getBoolean(KEY_FROM_CHOICES, true))

    /** Whether Veya learns from the actions the user picks: corrections and their phrasings. */
    val fromChoices: StateFlow<Boolean> = state.asStateFlow()

    fun setFromChoices(enabled: Boolean) {
        state.value = enabled
        preferences.edit { putBoolean(KEY_FROM_CHOICES, enabled) }
    }

    private companion object {
        const val FILE = "learning"
        const val KEY_FROM_CHOICES = "from_choices"
    }
}
