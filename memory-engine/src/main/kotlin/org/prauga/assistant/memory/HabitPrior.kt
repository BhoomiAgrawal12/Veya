// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.memory

import kotlin.math.ln
import kotlin.math.pow
import org.prauga.assistant.core.ChoiceOrder
import org.prauga.assistant.core.IntentChoice
import org.prauga.assistant.intent.IntentEngine

/**
 * Orders choices by the user's habits for [now]. A habit scores ln(1 + runs) + [PART_WEIGHT] ×
 * ln(1 + runs in this part of day) + ln(1 + runs on this kind of day, weekday or weekend). Each
 * term grows ever slower, so an action used a hundred times at other hours doesn't bury one the
 * user runs every morning when it is morning. Choices with no habit score 0 and go after the rest,
 * and equal scores keep the order they came in.
 *
 * With a [clock], a habit the user stopped using fades: its score halves for every [HALF_LIFE_DAYS]
 * since it last ran, so last month's routine gives way to this week's.
 */
class HabitPrior(
    private val habits: () -> List<Habit>,
    private val now: () -> Moment,
    private val clock: (() -> Long)? = null,
) : ChoiceOrder {
    override fun order(choices: List<IntentChoice>): List<IntentChoice> {
        val known = habits()
        if (known.isEmpty()) return choices
        val byAction = known.associateBy { it.intentId to it.action }
        val moment = now()
        val at = clock?.invoke()
        return choices.sortedByDescending { choice ->
            byAction[choice.intentId to actionOf(choice.entities)]?.let { score(it, moment, at) }
                ?: 0.0
        }
    }

    fun top(limit: Int): List<Habit> {
        val moment = now()
        val at = clock?.invoke()
        return habits()
            .sortedWith(
                compareByDescending<Habit> { score(it, moment, at) }
                    .thenByDescending { it.lastRanAt },
            )
            .take(limit)
    }

    companion object {
        const val PART_WEIGHT = 2

        /** Days without a run after which a habit counts half as much. */
        const val HALF_LIFE_DAYS = 30.0

        fun score(habit: Habit, now: Moment): Double {
            val sameDay = if (now.weekend) habit.weekend else habit.weekday
            return ln(1.0 + habit.count) +
                PART_WEIGHT * ln(1.0 + habit.at(now.partOfDay)) +
                ln(1.0 + sameDay)
        }

        /**
         * [score], faded by the time since [habit] last ran when [at] (the time now) is known: one
         * that ran [HALF_LIFE_DAYS] ago counts half.
         */
        fun score(habit: Habit, now: Moment, at: Long?): Double {
            val base = score(habit, now)
            if (at == null) return base
            val days = (at - habit.lastRanAt).coerceAtLeast(0L).toDouble() / DAY_MILLIS
            return base * 0.5.pow(days / HALF_LIFE_DAYS)
        }

        private const val DAY_MILLIS = 86_400_000.0

        fun actionOf(entities: Map<String, String>): Map<String, String> = entities.filterKeys {
            it.startsWith(IntentEngine.ACTION_ENTITY)
        }
    }
}
