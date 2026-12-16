// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.capabilities.reminders

import java.time.Duration
import java.time.ZonedDateTime
import org.prauga.assistant.intent.PatternMatcher
import org.prauga.assistant.intent.Utterance
import org.prauga.assistant.understanding.Durations
import org.prauga.assistant.understanding.Lexicon
import org.prauga.assistant.understanding.Numbers
import org.prauga.assistant.understanding.Times

/**
 * What the user says while Veya calls with a reminder. Only these few answers are read there, so
 * nothing else can run from a call, even over the lock screen.
 */
class ReminderCallReplies(lexicon: Lexicon) {
    sealed interface Reply {
        data class Snooze(val length: Duration) : Reply

        data class Later(val at: ZonedDateTime) : Reply

        data object Done : Reply
    }

    private val fillers = Utterance.Fillers.of(lexicon)
    private val snooze = PatternMatcher.from(SNOOZE, lexicon.phrases(SNOOZE))
    private val later = PatternMatcher.from(LATER, lexicon.phrases(LATER))
    private val done = PatternMatcher.from(DONE, lexicon.phrases(DONE))
    private val numbers = Numbers(lexicon)
    private val durations = Durations(lexicon, numbers)
    private val times = Times(lexicon)

    fun read(text: String, now: ZonedDateTime): Reply? {
        val utterance = Utterance(text, fillers)
        if (utterance.normalized.isEmpty()) return null
        snooze.match(utterance)?.let { match ->
            val said = match.entities[LENGTH] ?: return Reply.Snooze(DEFAULT_SNOOZE)
            val length =
                durations.parse(said)
                    ?: numbers.parse(said)?.let { Duration.ofSeconds((it * MINUTE).toLong()) }
            return length?.takeIf { !it.isZero && !it.isNegative }?.let { Reply.Snooze(it) }
        }
        later.match(utterance)?.let { match ->
            val at = match.entities[WHEN]?.let { times.parse(it, now) }?.at
            return at?.takeIf { it.isAfter(now) }?.let { Reply.Later(it) }
        }
        return Reply.Done.takeIf { done.match(utterance) != null }
    }

    companion object {
        val DEFAULT_SNOOZE: Duration = Duration.ofMinutes(10)

        /** A bare number after "snooze" counts minutes. */
        private const val MINUTE = 60.0
        private const val SNOOZE = "reminder.call.snooze"
        private const val LATER = "reminder.call.later"
        private const val DONE = "reminder.call.done"
        private const val LENGTH = "length"
        private const val WHEN = "when"
    }
}
