// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.speech

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import timber.log.Timber

/** The phone's text-to-speech engine, limited to voices that are installed and need no network. */
class OfflineVoiceOutput(context: Context) : VoiceOutput {
    private val context = context.applicationContext
    private val listed = MutableStateFlow<List<OfflineVoice>>(emptyList())
    private var engine: TextToSpeech? = null
    private var ready = false
    private var pending: Spoken? = null
    private var finishing: Spoken? = null
    private val main = Handler(Looper.getMainLooper())

    private class Spoken(
        val phrases: List<Phrase>,
        val voiceName: String?,
        val onDone: (() -> Unit)?,
    )

    override val voices: StateFlow<List<OfflineVoice>> = listed.asStateFlow()

    override fun load() {
        engine()
    }

    override fun speak(phrases: List<Phrase>, voiceName: String?, onDone: (() -> Unit)?) {
        val spoken = Spoken(phrases.filter { it.text.isNotBlank() }, voiceName, onDone)
        val tts = engine()
        if (ready) say(tts, spoken) else pending = spoken
    }

    override fun stop() {
        pending = null
        finishing = null
        if (ready) engine?.stop()
    }

    private fun engine(): TextToSpeech =
        engine ?: TextToSpeech(context) { status -> onReady(status) }.also { engine = it }

    private fun onReady(status: Int) {
        val tts = engine ?: return
        val waiting = pending
        pending = null
        if (status != TextToSpeech.SUCCESS) {
            Timber.w("Text-to-speech engine failed to start: %d", status)
            waiting?.onDone?.let { done -> main.post { done() } }
            return
        }
        ready = true
        tts.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit

                override fun onDone(utteranceId: String?) = finished(utteranceId)

                @Deprecated("Called by engines older than API 21")
                override fun onError(utteranceId: String?) = finished(utteranceId)

                override fun onError(utteranceId: String?, errorCode: Int) = finished(utteranceId)
            },
        )
        listed.value =
            offline(tts)
                .map { OfflineVoice(it.name, it.locale) }
                .sortedWith(compareBy({ it.locale.displayName }, { it.name }))
        waiting?.let { say(tts, it) }
    }

    private fun say(tts: TextToSpeech, spoken: Spoken) {
        val voice = pick(offline(tts), spoken.voiceName, tts.defaultVoice, Locale.getDefault())
        if (voice == null || spoken.phrases.isEmpty()) {
            if (voice == null) Timber.i("No offline voice installed; not speaking")
            spoken.onDone?.let { done -> main.post { done() } }
            return
        }
        tts.setVoice(voice)
        finishing = spoken
        spoken.phrases.forEachIndexed { i, phrase ->
            // Engines read pitch and rate when each utterance is queued.
            tts.setPitch(phrase.pitch)
            tts.setSpeechRate(phrase.rate)
            val mode = if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            tts.speak(phrase.text, mode, null, utteranceId(i, spoken.phrases.lastIndex))
            if (phrase.pauseMillis > 0) {
                tts.playSilentUtterance(phrase.pauseMillis, TextToSpeech.QUEUE_ADD, "$PAUSE_ID$i")
            }
        }
        tts.setPitch(1f)
        tts.setSpeechRate(1f)
    }

    private fun finished(utteranceId: String?) {
        if (utteranceId != LAST_ID) return
        main.post {
            val done = finishing
            finishing = null
            done?.onDone?.invoke()
        }
    }

    private fun utteranceId(index: Int, last: Int) =
        if (index == last) LAST_ID else "$UTTERANCE_ID$index"

    private fun offline(tts: TextToSpeech): List<Voice> {
        val all: Set<Voice> = tts.voices ?: emptySet()
        return all.filter(::worksOffline)
    }

    internal companion object {
        private const val UTTERANCE_ID = "veya-reply-"
        private const val PAUSE_ID = "veya-pause-"
        private const val LAST_ID = "veya-reply-last"

        fun worksOffline(voice: Voice): Boolean =
            !voice.isNetworkConnectionRequired &&
                TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in voice.features.orEmpty()

        /**
         * The voice to speak with: the chosen one, else the engine's default, else any offline
         * voice in the phone's language. Only voices in [offline] are ever returned.
         */
        fun pick(offline: List<Voice>, chosen: String?, default: Voice?, locale: Locale): Voice? =
            offline.firstOrNull { it.name == chosen }
                ?: offline.firstOrNull { it.name == default?.name }
                ?: offline.firstOrNull { it.locale.language == locale.language }
    }
}
