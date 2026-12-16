// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.voice

import org.prauga.assistant.speech.Prosody
import org.prauga.assistant.speech.SpeakReplies
import org.prauga.assistant.speech.Tone
import org.prauga.assistant.speech.VoiceOutput

/** Says Veya's replies aloud when the user's spoken-reply setting asks for it. */
class ReplyVoice(
    private val mode: () -> SpeakReplies,
    private val voice: () -> String?,
    private val output: VoiceOutput,
) {
    constructor(
        settings: VoiceSettings,
        output: VoiceOutput,
    ) : this({ settings.speakReplies.value }, { settings.voice.value }, output)

    fun reply(text: String, askedByVoice: Boolean, tone: Tone = Tone.ANSWER) {
        if (text.isBlank() || !mode().speaks(askedByVoice)) return
        output.speak(Prosody.shape(text, tone), voice())
    }

    /**
     * Says [text] as a greeting when the user opened Veya by voice and wants spoken replies, then
     * calls [then] once it has finished, so listening doesn't hear Veya's own voice.
     */
    fun greet(text: String, then: () -> Unit) {
        if (text.isBlank() || !mode().speaks(askedByVoice = true)) return then()
        output.speak(Prosody.shape(text, Tone.GREETING), voice(), then)
    }

    fun stop() = output.stop()
}
