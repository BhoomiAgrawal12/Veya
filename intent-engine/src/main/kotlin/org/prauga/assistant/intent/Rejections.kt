// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.intent

import org.prauga.assistant.understanding.Lexicon
import org.prauga.assistant.understanding.Phrase

/**
 * What the user says when the action Veya just ran isn't what they meant: "no", "that's wrong",
 * "not what I meant". From the lexicon's `follow.wrong` phrases, matched against the whole request;
 * a language without them hears none.
 */
class Rejections(phrases: List<Phrase>) {
    private val matcher = PatternMatcher.from(ID, phrases)

    fun heard(utterance: Utterance): Boolean = matcher.match(utterance) != null

    companion object {
        const val ID = "follow.wrong"

        val NONE = Rejections(emptyList())

        fun of(lexicon: Lexicon) = Rejections(lexicon.phrases(ID))
    }
}
