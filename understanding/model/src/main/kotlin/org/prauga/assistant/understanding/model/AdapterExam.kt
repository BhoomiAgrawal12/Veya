// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.understanding.model

/**
 * The test a new adapter passes before Veya uses it. On the [golden] requests shipped with Veya, it
 * may lose at most [COMMANDS_LOST] built-in command the unchanged model gets right, and no request
 * the unchanged model abstains on may start to act. On the user's [heldOut] corrections, which no
 * adapter trains on, it must get more right than the adapter in use, or, when both get every one
 * right, be surer of them.
 */
class AdapterExam(private val golden: List<Example>, private val heldOut: List<Example>) {
    fun take(space: ActionSpace, candidate: Adapter, current: Adapter?): ExamResult {
        val commands = golden.filter { it.target != null && space.indexOf(it.target) != null }
        val abstains = golden.filter { it.target == null }
        val held = heldOut.filter { space.indexOf(it.target) != null }
        fun Example.rightWith(adapter: Adapter?) =
            space.decide(vector, adapter) == space.indexOf(target)
        fun lost(examples: List<Example>) = examples.count {
            it.rightWith(null) && !it.rightWith(candidate)
        }
        fun loss(adapter: Adapter?) = held.sumOf {
            space.loss(it.vector, space.indexOf(it.target) ?: 0, adapter).toDouble()
        }
        return ExamResult(
            commands = commands.size,
            commandsLost = lost(commands),
            abstains = abstains.size,
            abstainsLost = lost(abstains),
            heldOut = held.size,
            heldOutBefore = held.count { it.rightWith(current) },
            heldOutAfter = held.count { it.rightWith(candidate) },
            lossBefore = loss(current),
            lossAfter = loss(candidate),
        )
    }

    companion object {
        /** Built-in commands an adapter may lose: one, for a phrase the user taught otherwise. */
        const val COMMANDS_LOST = 1

        /** Held-out corrections below which no comparison means anything. */
        const val MIN_HELD_OUT = 2
    }
}

/**
 * What [AdapterExam] measured: golden [commands] and [abstains] the unchanged model got right that
 * the new adapter gets wrong, and right answers on the held-out corrections before and after it.
 */
data class ExamResult(
    val commands: Int,
    val commandsLost: Int,
    val abstains: Int,
    val abstainsLost: Int,
    val heldOut: Int,
    val heldOutBefore: Int,
    val heldOutAfter: Int,
    val lossBefore: Double,
    val lossAfter: Double,
) {
    val keepsCommands: Boolean
        get() = commandsLost <= AdapterExam.COMMANDS_LOST

    val keepsAbstaining: Boolean
        get() = abstainsLost == 0

    val beatsCurrent: Boolean
        get() =
            heldOut >= AdapterExam.MIN_HELD_OUT &&
                (heldOutAfter > heldOutBefore ||
                    (heldOutBefore == heldOut && heldOutAfter == heldOut && lossAfter < lossBefore))

    val passed: Boolean
        get() = keepsCommands && keepsAbstaining && beatsCurrent
}
