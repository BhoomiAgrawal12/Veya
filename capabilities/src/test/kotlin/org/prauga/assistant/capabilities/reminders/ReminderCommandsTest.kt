// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.capabilities.reminders

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.prauga.assistant.capabilities.commands.CapabilityCommands
import org.prauga.assistant.capabilities.commands.FakeMyInformationStore
import org.prauga.assistant.context.ReminderState
import org.prauga.assistant.intent.FollowUps
import org.prauga.assistant.intent.IntentEngine
import org.prauga.assistant.intent.IntentOutcome
import org.prauga.assistant.intent.PlatformGate
import org.prauga.assistant.intent.Resolution
import org.prauga.assistant.intent.Utterance
import org.prauga.assistant.platform.android.DeviceHandlers
import org.prauga.assistant.understanding.Lexicon
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReminderCommandsTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val lexicon = Lexicon.english()
    private var now = ZonedDateTime.of(2026, 11, 24, 10, 15, 0, 0, ZoneId.systemDefault())
    private val store = FakeReminderStore()
    private val access = FakeReminderAccess()
    private val times = ReminderTimes(context)
    private val gate =
        object : PlatformGate {
            override val sdkInt = 35

            override fun isGranted(permission: String) = true
        }
    private val engine =
        IntentEngine(
            DeviceHandlers.create(context, lexicon) +
                CapabilityCommands.create(
                    context,
                    lexicon,
                    { now },
                    myInformation = FakeMyInformationStore(),
                    reminders = store,
                    reminderAccess = access,
                ),
            gate,
            Utterance.Fillers.of(lexicon),
            followUps = FollowUps.of(lexicon),
        )

    private fun resolve(text: String) = engine.resolve(text)

    private fun intentOf(text: String): String? =
        (resolve(text) as? Resolution.Matched)?.candidate?.match?.intentId

    private fun execute(resolution: Resolution): IntentOutcome {
        val candidate = (resolution as Resolution.Matched).candidate
        return runBlocking { candidate.handler.execute(candidate.match) }
    }

    private fun run(text: String): IntentOutcome = execute(resolve(text))

    private fun reply(text: String): String = (run(text) as IntentOutcome.Reply).text

    private fun at(hour: Int, minute: Int = 0, days: Long = 0): Long =
        now.plusDays(days).withHour(hour).withMinute(minute).toInstant().toEpochMilli()

    private fun clock(millis: Long): String =
        times.clock(Instant.ofEpochMilli(millis).atZone(now.zone))

    @Test
    fun understandsEveryWayOfAskingForACall() {
        listOf(
                "call me at 6 to remind me about the dentist",
                "ring me in 20 minutes about the oven",
                "remind me at 7 pm to call mom",
                "remind me to call mom at 7 pm",
                "can you remind me tomorrow to water the plants",
                "call me at 6",
                "set a reminder for 6 to call mom",
                "add a reminder",
                "remind me",
            )
            .forEach {
                assertTrue(
                    it,
                    resolve(it).let { r ->
                        intentOf(it) == ReminderCommand.ID || r is Resolution.MissingParameter
                    },
                )
            }
        assertEquals("me.relation.save", intentOf("call me Al"))
        assertEquals("command.call.contact", intentOf("call mom"))
    }

    @Test
    fun keepsTheReminderAndSaysWhenItWillCall() {
        assertEquals(
            "I'll call you at ${clock(at(18))} to remind you about the dentist.",
            reply("call me at 6 to remind me about the dentist"),
        )
        assertEquals(
            "I'll call you at ${clock(at(10, 35))} to remind you about the oven.",
            reply("ring me in 20 minutes about the oven"),
        )
        assertEquals(
            "I'll call you at ${clock(at(19))} to remind you to call mom.",
            reply("remind me to call mom at 7 pm"),
        )
        assertEquals(
            "I'll call you tomorrow at ${clock(at(9, days = 1))} " +
                "to remind you to water the plants.",
            reply("remind me tomorrow to water the plants"),
        )
        assertEquals("I'll call you at ${clock(at(18))}.", reply("call me at 6"))
        assertEquals(
            listOf(
                at(10, 35) to "about the oven",
                at(18) to "about the dentist",
                at(18) to "",
                at(19) to "to call mom",
                at(9, days = 1) to "to water the plants",
            ),
            store.current.value.map { it.at to it.text },
        )
    }

    @Test
    fun aReasonWithoutAJoiningWordIsAbout() {
        reply("remind me at 7 pm the dentist")
        assertEquals("about the dentist", store.current.value.single().text)
    }

    @Test
    fun asksWhenAndThenWhatAbout() {
        val missingWhen = resolve("remind me about the dentist") as Resolution.MissingParameter
        assertEquals("when", missingWhen.parameter.name)
        val bare = resolve("remind me") as Resolution.MissingParameter
        assertEquals("when", bare.parameter.name)
        val missingAbout =
            engine.resolve(ReminderCommand.ID, bare.candidate.match.entities + ("when" to "at 6"))
                as Resolution.MissingParameter
        assertEquals("about", missingAbout.parameter.name)
        assertTrue(missingAbout.parameter.verbatim)
        val told =
            engine.resolve(
                ReminderCommand.ID,
                missingAbout.candidate.match.entities + ("about" to "call mom"),
            )
        execute(told)
        assertEquals("about call mom", store.current.value.single().text)
        val both = engine.resolve(ReminderCommand.ID, mapOf("when" to "at 6 to call mom"))
        execute(both)
        assertEquals("to call mom", store.current.value.last().text)
    }

    @Test
    fun aPastOrUnreadableTimeIsSaidPlainly() {
        assertTrue(
            execute(engine.resolve(ReminderCommand.ID, mapOf("when" to "soonish")))
                is IntentOutcome.Failed,
        )
        assertTrue(store.current.value.isEmpty())
    }

    @Test
    fun aChangeRightAfterMovesTheReminderInsteadOfAddingOne() {
        val first = resolve("remind me at 6 about the dentist") as Resolution.Matched
        execute(first)
        val changed = engine.follow("make it 7", first.candidate.match)
        val text = (execute(changed) as IntentOutcome.Reply).text
        assertTrue(text, text.startsWith("Changed."))
        assertEquals(listOf(at(19)), store.current.value.map { it.at })
        now = now.plusMinutes(5)
        reply("remind me at 8 pm about the dentist")
        assertEquals(2, store.current.value.size)
    }

    @Test
    fun asksOnceForExactAlarmsAndFullScreenCallsThenOnlySaysSo() {
        access.allowed = emptySet()
        val first = run("call me at 6 about the dentist") as IntentOutcome.Choices
        assertTrue(first.text, first.text.contains("a few minutes late"))
        assertEquals(
            listOf(ReminderAccess.Kind.EXACT.name, ReminderAccess.Kind.FULL_SCREEN.name),
            first.options.map { it.entities.getValue(ReminderAccessCommand.KIND) },
        )
        val option = first.options.first()
        val opened = execute(engine.resolve(option.intentId, option.entities))
        assertTrue(opened is IntentOutcome.Reply)
        assertEquals(listOf(ReminderAccess.Kind.EXACT), access.opened)
        val second = run("call me at 7 about the oven")
        assertTrue(second is IntentOutcome.Reply)
        assertTrue((second as IntentOutcome.Reply).text.contains("a few minutes late"))
        assertTrue(engine.everything().none { it.match.intentId == ReminderAccessCommand.ID })
    }

    @Test
    fun saysSoWhenNotificationsAreOff() {
        access.notifications = false
        assertTrue(reply("call me at 6").contains("won't ring"))
    }

    @Test
    fun listsTheRemindersSoonestFirst() {
        assertEquals("You have no reminders.", reply("what are my reminders"))
        reply("remind me tomorrow to call mom")
        reply("call me at 6 about the dentist")
        val dentist = store.current.value.first()
        runBlocking { store.mark(dentist.id, ReminderState.MISSED) }
        listOf("show my reminders", "do i have any reminders", "what reminders do i have").forEach {
            assertEquals(it, RemindersCommand.ID, intentOf(it))
        }
        assertEquals(
            "You have 2 reminders: at ${clock(at(18))} about the dentist (missed) and " +
                "tomorrow at ${clock(at(9, days = 1))} to call mom.",
            reply("what are my reminders"),
        )
    }

    @Test
    fun cancelsTheReminderTheUserNamesAndAsksWhichWhenUnclear() {
        reply("call me at 6 about the dentist")
        reply("remind me at 7 pm to call mom")
        reply("remind me at 8 pm to call dad")
        assertEquals(
            "Cancelled the reminder at ${clock(at(18))} about the dentist.",
            reply("cancel the dentist reminder"),
        )
        val which = run("cancel my reminder") as IntentOutcome.Choices
        assertEquals(2, which.options.size)
        val momOnly = run("cancel my reminder to call mom")
        assertTrue(momOnly is IntentOutcome.Reply)
        assertEquals(listOf("to call dad"), store.current.value.map { it.text })
        assertTrue(run("cancel the dentist reminder") is IntentOutcome.Failed)
        reply("remind me at 9 pm to lock up")
        assertEquals("Cancelled all 2 reminders.", reply("cancel all reminders"))
        assertTrue(store.current.value.isEmpty())
    }

    @Test
    fun aReminderIsNotACalendarEvent() {
        val asked = resolve("add a reminder") as Resolution.MissingParameter
        assertEquals(ReminderCommand.ID, asked.candidate.match.intentId)
    }

    @Test
    fun readsWhatTheUserSaysDuringACall() {
        val replies = ReminderCallReplies(lexicon)
        assertEquals(
            ReminderCallReplies.Reply.Snooze(Duration.ofMinutes(5)),
            replies.read("snooze 5 minutes", now),
        )
        assertEquals(
            ReminderCallReplies.Reply.Snooze(Duration.ofMinutes(10)),
            replies.read("Snooze.", now),
        )
        assertEquals(
            ReminderCallReplies.Reply.Snooze(Duration.ofMinutes(15)),
            replies.read("snooze for 15", now),
        )
        assertEquals(
            ReminderCallReplies.Reply.Later(now.withHour(20).withMinute(0)),
            replies.read("call me again at 8", now),
        )
        assertEquals(
            ReminderCallReplies.Reply.Later(now.plusDays(1).withHour(9).withMinute(0)),
            replies.read("remind me tomorrow", now),
        )
        listOf("Okay, thanks!", "done", "got it", "thank you").forEach {
            assertEquals(it, ReminderCallReplies.Reply.Done, replies.read(it, now))
        }
        assertNull(replies.read("what's the weather", now))
    }

    @Test
    fun splitsTheTimeFromTheReasonAtEitherEnd() {
        val words = ReminderWords(lexicon)
        val start = words.split("at 6 to remind me about the dentist", now)
        assertEquals("at 6" to "to remind me about the dentist", start.said to start.topic)
        val end = words.split("to call mom at 7 pm", now)
        assertEquals("at 7 pm" to "to call mom", end.said to end.topic)
        val none = words.split("the dentist", now)
        assertEquals(null to "the dentist", none.said to none.topic)
        assertEquals(
            ReminderWords.Topic("about the dentist", true),
            words.topic("to remind me about the dentist"),
        )
        assertEquals(ReminderWords.Topic("the oven", false), words.topic("the oven"))
    }
}
