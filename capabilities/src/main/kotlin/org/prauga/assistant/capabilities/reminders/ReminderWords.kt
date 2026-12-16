// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.capabilities.reminders

import java.time.ZonedDateTime
import org.prauga.assistant.understanding.Lexicon
import org.prauga.assistant.understanding.ParsedTime
import org.prauga.assistant.understanding.Times

/**
 * Reads what follows "remind me": when to call, at its start or end ("at 6 about the dentist", "to
 * call mom at 7 pm"), and what about. The longest run of words that reads as a time wins.
 */
class ReminderWords(lexicon: Lexicon, private val times: Times = Times(lexicon)) {
    private val leads = lexicon.table(LEAD)
    private val links = lexicon.table(LINK)
    private val fillers = lexicon.table(TIME_FILLER)

    /** [time] read from the words [said]; [topic] is what is left, possibly empty. */
    data class Split(val time: ParsedTime?, val said: String?, val topic: String)

    /** What to be reminded of, and whether it starts with a word that joins it to "remind you". */
    data class Topic(val text: String, val linked: Boolean)

    fun split(text: String, now: ZonedDateTime): Split {
        val words = text.trim().split(SPACES).filter { it.isNotEmpty() }
        var best: Split? = null
        var length = 0
        for (start in words.indices) {
            if (!times.begins(words[start])) continue
            val ends = if (start == 0) words.size downTo 1 else words.size..words.size
            for (end in ends) {
                if (end - start <= length) break
                val time = times.parse(words.subList(start, end).joinToString(" "), now) ?: continue
                var last = end
                // "at 7 pm the dentist": "the" may stand in a time, but here it starts the reason.
                while (start == 0 && last > 1 && words[last - 1].lowercase() in fillers) last--
                val rest = words.subList(0, start) + words.subList(last, words.size)
                best =
                    Split(
                        time,
                        words.subList(start, last).joinToString(" "),
                        rest.joinToString(" "),
                    )
                length = end - start
            }
        }
        return best ?: Split(null, null, text.trim())
    }

    fun topic(text: String): Topic {
        var words = text.trim().split(SPACES).filter { it.isNotEmpty() }
        while (true) {
            val lead = leads.at(words.map { it.lowercase() }, 0) ?: break
            words = words.drop(lead.consumed)
        }
        val joined = words.joinToString(" ")
        return Topic(joined, words.firstOrNull()?.lowercase() in links)
    }

    private companion object {
        val SPACES = Regex("\\s+")
        const val LEAD = "reminder.lead"
        const val LINK = "reminder.link"
        const val TIME_FILLER = "time.filler"
    }
}
