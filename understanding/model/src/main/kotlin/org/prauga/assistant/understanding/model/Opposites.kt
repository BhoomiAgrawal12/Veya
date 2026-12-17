// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.understanding.model

/**
 * Pairs of words that turn a request into its opposite ("on" and "off", "open" and "close"). Two
 * requests can embed very close and still mean opposite things ("turn wifi on", "turn wifi off"),
 * so a correction learned for one is never recalled for, or merged with, the other.
 */
class Opposites(pairs: List<Pair<String, String>>) {
    private val opposite: Map<String, Set<String>> =
        buildMap<String, MutableSet<String>> {
            for ((a, b) in pairs) {
                getOrPut(a) { HashSet() } += b
                getOrPut(b) { HashSet() } += a
            }
        }

    /**
     * True when one of [a] and [b] has a word the other doesn't, and the other has that word's
     * opposite the first doesn't: "turn wifi on" and "turn wifi off", not "on and off" and "off".
     */
    fun contradict(a: String, b: String): Boolean {
        if (opposite.isEmpty() || a == b) return false
        val first = words(a)
        val second = words(b)
        for (word in first) {
            if (word in second) continue
            val others = opposite[word] ?: continue
            if (others.any { it in second && it !in first }) return true
        }
        return false
    }

    companion object {
        /** No pairs: nothing contradicts. */
        val NONE = Opposites(emptyList())

        private const val FILE = "opposites.txt"

        // Absolute, because release builds rename and move this class away from the file.
        private const val PATH = "/org/prauga/assistant/understanding/model/$FILE"

        /** The pairs of the data file `opposites.txt`: two words per line, `#` starts a comment. */
        fun load(): Opposites =
            parse(
                requireNotNull(Opposites::class.java.getResource(PATH)) { "Missing $FILE" }
                    .readText(),
            )

        fun parse(text: String): Opposites =
            Opposites(
                text
                    .lineSequence()
                    .map { it.substringBefore('#').trim() }
                    .filter { it.isNotEmpty() }
                    .map { line ->
                        val words = line.split(SPACES)
                        require(words.size == 2) { "Not a pair: $line" }
                        words[0].lowercase() to words[1].lowercase()
                    }
                    .toList(),
            )

        private val SPACES = Regex("\\s+")

        private fun words(text: String): Set<String> =
            text.split(' ').filterTo(HashSet()) { it.isNotEmpty() }
    }
}
