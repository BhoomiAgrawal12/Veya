// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.understanding.model

import java.util.Random
import kotlin.math.abs
import kotlin.math.sqrt
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdapterTrainerTest {
    private val world = SyntheticWorld()
    private val trainer = AdapterTrainer()

    private fun right(examples: List<Example>, adapter: Adapter?) = examples.count {
        world.space.decide(it.vector, adapter) == world.space.indexOf(it.target)
    }

    private fun train(taught: List<Example>, habits: Map<String, Int> = emptyMap()) =
        trainer.train(
            world.space,
            taught,
            world.golden.map {
                Example(it.vector, it.target, if (it.target == null) 1f else 0.25f)
            },
            habits,
            SyntheticWorld.VERSION,
            0L,
        )

    @Test
    fun learnsTheUsersPhrasingsAndGeneralisesToNewOnes() {
        val taught = (0 until 4).flatMap { action -> List(8) { world.phrasing(action) } }
        val unseen = (0 until 4).flatMap { action -> List(10) { world.phrasing(action) } }
        assertEquals(0, right(unseen, null))
        val adapter = train(taught)
        assertTrue(
            "taught ${right(taught, adapter)}",
            right(taught, adapter) >= taught.size * 9 / 10,
        )
        assertTrue(
            "unseen ${right(unseen, adapter)}",
            right(unseen, adapter) >= unseen.size * 8 / 10,
        )
    }

    @Test
    fun keepsTheCommandsAndAbstentions() {
        val taught = (0 until 4).flatMap { action -> List(8) { world.phrasing(action) } }
        val adapter = train(taught)
        val commands = (0 until world.actions).flatMap { a -> List(10) { world.command(a) } }
        val outOfScope = (0 until world.actions).flatMap { a -> List(10) { world.outOfScope(a) } }
        assertEquals(commands.size, right(commands, null))
        assertEquals(outOfScope.size, right(outOfScope, null))
        assertEquals(commands.size, right(commands, adapter))
        assertEquals(outOfScope.size, right(outOfScope, adapter))
    }

    @Test
    fun theSameExamplesAlwaysGiveTheSameAdapter() {
        val taught = (0 until 3).flatMap { action -> List(6) { world.phrasing(action) } }
        val habits = mapOf(world.keys[1] to 12)
        val first = train(taught, habits)
        val second = train(taught, habits)
        assertArrayEquals(first.down, second.down, 0f)
        assertArrayEquals(first.up, second.up, 0f)
        assertEquals(first.bias, second.bias)
    }

    @Test
    fun noScoreMovesMoreThanTheCap() {
        val taught = (0 until 4).flatMap { action -> List(8) { world.phrasing(action) } }
        val adapter = train(taught)
        val random = Random(3)
        repeat(200) {
            val request = FloatArray(world.dimension) { random.nextGaussian().toFloat() }
            val norm = sqrt(request.fold(0f) { sum, v -> sum + v * v })
            for (i in request.indices) request[i] /= norm
            val before = world.space.scores(request, null)
            val after = world.space.scores(request, adapter)
            for (i in before.indices) assertTrue(abs(after[i] - before[i]) <= Adapter.CAP + 1e-6f)
        }
    }

    @Test
    fun habitsAloneOnlyNudgeTheBiases() {
        val adapter = train(emptyList(), mapOf(world.keys[2] to 40, world.keys[3] to 2))
        val bias = adapter.bias
        assertTrue((bias[world.keys[2]] ?: 0f) > (bias[world.keys[3]] ?: 0f))
        assertTrue(bias.values.all { abs(it) < Adapter.CAP })
    }

    @Test
    fun trainsTheMostAPhoneKeepsInAboutASecond() {
        val big = SyntheticWorld(actions = 52, dimension = 256, seed = 11L)
        val taught = (0 until MOST_TAUGHT).map { big.phrasing(it % 20) }
        val anchors = (0 until 90).map { big.command(it % big.actions) }
        val started = System.nanoTime()
        trainer.train(big.space, taught, anchors, emptyMap(), SyntheticWorld.VERSION, 0L)
        val millis = (System.nanoTime() - started) / 1_000_000
        assertTrue("$millis ms", millis < 5_000)
    }

    private companion object {
        const val MOST_TAUGHT = 200
    }
}
