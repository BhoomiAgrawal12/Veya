// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.reminders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.Lazy
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.ZonedDateTime
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.prauga.assistant.ApplicationScope
import org.prauga.assistant.IoDispatcher
import org.prauga.assistant.capabilities.reminders.ReminderCallReplies
import org.prauga.assistant.context.ReminderState
import org.prauga.assistant.speech.VoiceEvent
import org.prauga.assistant.speech.VoiceInput
import org.prauga.assistant.voice.ReplyVoice

/**
 * One reminder call: rings until answered, then says the reminder and takes snooze, a later time or
 * done, by button or by voice. Leaving an answered call counts as done.
 */
@HiltViewModel
class ReminderCallViewModel
@Inject
constructor(
    private val reminders: ScheduledReminders,
    private val text: ReminderCallText,
    private val replies: Lazy<ReminderCallReplies>,
    private val voice: ReplyVoice,
    private val input: VoiceInput,
    @param:IoDispatcher private val io: CoroutineDispatcher,
    @param:ApplicationScope private val scope: CoroutineScope,
) : ViewModel() {
    private val mutable = MutableStateFlow(ReminderCallUiState())
    val state: StateFlow<ReminderCallUiState> = mutable.asStateFlow()

    private var id: Long? = null
    private var microphone = false
    private var watching: Job? = null
    private var listening: Job? = null

    fun onEvent(event: ReminderCallEvent) {
        when (event) {
            is ReminderCallEvent.Show -> show(event)
            ReminderCallEvent.Answer -> answer()
            ReminderCallEvent.Decline -> end { reminders.miss(it) }
            ReminderCallEvent.Snooze -> later(now().plus(ReminderCallReplies.DEFAULT_SNOOZE))
            ReminderCallEvent.Done -> done()
            ReminderCallEvent.Listen -> listen()
            ReminderCallEvent.FinishListening -> input.finish()
        }
    }

    /** The user left the screen: an answered call has been heard. */
    fun left() {
        if (mutable.value.stage == ReminderCallUiState.Stage.TALKING) done()
    }

    private fun show(event: ReminderCallEvent.Show) {
        if (id == event.id && mutable.value.stage != ReminderCallUiState.Stage.ENDED) return
        id = event.id
        microphone = event.microphone
        viewModelScope.launch {
            withContext(io) { reminders.load() }
            val reminder = reminders.find(event.id)
            if (reminder == null) {
                mutable.update { it.copy(stage = ReminderCallUiState.Stage.ENDED) }
                return@launch
            }
            mutable.value =
                ReminderCallUiState(
                    stage = ReminderCallUiState.Stage.RINGING,
                    reason = text.reason(reminder),
                    time = text.clock(reminder.at),
                    voice = input.isAvailable && event.microphone,
                )
            if (event.answered || reminder.state != ReminderState.RINGING) answer()
            else watch(event.id)
        }
    }

    /** Ends the ringing screen when the call is declined elsewhere or rings out. */
    private fun watch(id: Long) {
        watching?.cancel()
        watching = viewModelScope.launch {
            reminders.current.first { list ->
                list.none { it.id == id && it.state == ReminderState.RINGING }
            }
            if (mutable.value.stage == ReminderCallUiState.Stage.RINGING) {
                mutable.update { it.copy(stage = ReminderCallUiState.Stage.ENDED) }
            }
        }
    }

    private fun answer() {
        val id = id ?: return
        watching?.cancel()
        mutable.update { it.copy(stage = ReminderCallUiState.Stage.TALKING) }
        viewModelScope.launch {
            val reminder = withContext(io) { reminders.answer(id) } ?: return@launch end()
            voice.call(text.greeting(reminder, now())) { if (microphone) listen() }
        }
    }

    private fun listen() {
        if (listening?.isActive == true || !input.isAvailable) return
        voice.stop()
        mutable.update { it.copy(listening = true, heard = "", unclear = false) }
        listening = viewModelScope.launch {
            input.listen().collect { event ->
                when (event) {
                    is VoiceEvent.Partial -> mutable.update { it.copy(heard = event.text) }
                    is VoiceEvent.Level -> mutable.update { it.copy(level = event.level) }
                    is VoiceEvent.Heard -> heard(event.text)
                    is VoiceEvent.Failed ->
                        mutable.update { it.copy(listening = false, level = 0f) }
                }
            }
        }
    }

    private fun heard(said: String) {
        mutable.update { it.copy(listening = false, level = 0f, heard = said) }
        viewModelScope.launch {
            val current = now()
            when (val reply = withContext(io) { replies.get().read(said, current) }) {
                is ReminderCallReplies.Reply.Snooze -> later(current.plus(reply.length))
                is ReminderCallReplies.Reply.Later -> later(reply.at)
                ReminderCallReplies.Reply.Done -> done()
                null -> {
                    mutable.update { it.copy(unclear = true) }
                    voice.call(text.unclear()) {}
                }
            }
        }
    }

    private fun later(at: ZonedDateTime) {
        val millis = at.toInstant().toEpochMilli()
        end(text.again(millis, now())) { reminders.move(it, millis) }
    }

    private fun done() = end(text.done()) { reminders.remove(it) }

    /** Ends the call after [change]; says [farewell] first when the call was answered. */
    private fun end(farewell: String? = null, change: suspend (Long) -> Unit = {}) {
        val id = id ?: return
        val talking = mutable.value.stage == ReminderCallUiState.Stage.TALKING
        listening?.cancel()
        watching?.cancel()
        voice.stop()
        mutable.update { it.copy(stage = ReminderCallUiState.Stage.ENDED, listening = false) }
        // The screen closes now, so the change must outlive it.
        scope.launch { change(id) }
        if (talking && farewell != null) voice.call(farewell) {}
    }

    private fun now(): ZonedDateTime = ZonedDateTime.now()

    override fun onCleared() {
        listening?.cancel()
    }
}
