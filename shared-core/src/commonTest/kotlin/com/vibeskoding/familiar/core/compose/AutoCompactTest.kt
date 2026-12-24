package com.vibeskoding.familiar.core.compose

import com.vibeskoding.familiar.core.session.TurnState
import com.vibeskoding.familiar.core.transcript.NoticeVariant
import com.vibeskoding.familiar.core.transcript.TranscriptItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AutoCompactTest {
    private val own = PromptLimits.OWN_COMPACTION_MILLIS
    private val settle = PromptLimits.SETTLE_MILLIS

    /** Too long, then `/compact` typed and arrived. */
    private fun compactingRig(text: String = "big") = OutboxRig().apply {
        failsFor(text)
        pass(own + settle)
        arrives()
    }

    @Test
    fun compactsOnceAndSendsTheFailedMessageAgain() {
        val rig = OutboxRig()
        rig.failsFor("big")
        rig.pass(own - 1)
        assertEquals(emptyList(), rig.typedTexts)
        rig.pass(1 + settle)
        assertEquals(listOf("/compact"), rig.typedTexts)
        assertEquals(listOf("", "big"), rig.state.items.map { it.text })
        rig.arrives()
        rig.turn(TurnState.Compacting)
        rig.pass(120_000)
        assertEquals(PromptHold.Compaction, rig.state.items.single().hold)
        rig.shows(TranscriptItem::Compaction)
        rig.turn(TurnState.Idle)
        rig.pass(settle)
        assertEquals(listOf("/compact", "big"), rig.typedTexts)
        rig.arrives()
        rig.showsPrompt("big")
        rig.pass(PromptLimits.HOLD_MILLIS)
        assertEquals(2, rig.typed.size)
        assertTrue(rig.state.items.isEmpty())
    }

    @Test
    fun addsNothingWhenTheComputerCompactsFirst() {
        val rig = OutboxRig()
        rig.failsFor("big")
        rig.pass(own - 1)
        rig.shows(TranscriptItem::Compaction)
        rig.pass(60_000)
        assertEquals(emptyList(), rig.typedTexts)
        assertTrue(rig.state.atRest)
    }

    @Test
    fun waitsWhileTheComputerIsBusyWithIt() {
        val rig = OutboxRig()
        rig.failsFor("big")
        rig.turn(TurnState.Compacting)
        rig.pass(60_000)
        assertEquals(emptyList(), rig.typedTexts)
        rig.shows(TranscriptItem::Compaction)
        rig.turn(TurnState.Idle)
        rig.pass(60_000)
        assertEquals(emptyList(), rig.typedTexts)
    }

    @Test
    fun doesNothingWhenTheSettingIsOff() {
        val rig = OutboxRig()
        rig.on(OutboxEvent.AutoCompact(false))
        rig.failsFor("big")
        rig.pass(60_000)
        rig.on(OutboxEvent.AutoCompact(true))
        rig.pass(60_000)
        assertEquals(emptyList(), rig.typedTexts, "an old error is not dealt with later")
    }

    @Test
    fun reportsWhatTheComputerCannotCompact() {
        val errors = mapOf(
            "Prompt is too long · automatic compaction failed" to CompactionFailure.ComputerTried,
            "Prompt is too long: a single exchange cannot be compacted" to CompactionFailure.SingleExchange,
        )
        for ((error, why) in errors) {
            val rig = OutboxRig()
            rig.failsFor("big", error)
            rig.pass(60_000)
            assertEquals(emptyList(), rig.typedTexts, error)
            assertEquals(why, rig.state.compactionFailure, error)
        }
    }

    @Test
    fun ignoresEveryOtherFailure() {
        for (error in listOf("", "API error", "Error: Prompt is too long", "prompt is too long")) {
            val rig = OutboxRig()
            rig.failsFor("big", error)
            rig.pass(60_000)
            assertEquals(emptyList(), rig.typedTexts, error)
        }
    }

    @Test
    fun theSameErrorReadAgainGivesNoSecondCompaction() {
        val error = TranscriptItem.Failure(1, "Prompt is too long")
        val rig = compactingRig()
        rig.shows(TranscriptItem::Compaction)
        rig.on(OutboxEvent.Seen(error))
        rig.pass(60_000)
        assertEquals(1, rig.typedTexts.count { it == "/compact" })

        val restarted = Outbox.restore(emptyList(), rig.state.compaction.handledRecord)
        val again = Outbox.step(restarted, OutboxEvent.Seen(error), rig.now).state
        assertEquals(CompactionState.Quiet, again.compaction.state)
    }

    @Test
    fun aMessageThatFailsAgainAfterItsCompactionIsReported() {
        val rig = compactingRig()
        rig.shows(TranscriptItem::Compaction)
        rig.pass(settle)
        rig.arrives()
        rig.failsFor("big")
        rig.pass(PromptLimits.HOLD_MILLIS)
        assertEquals(listOf("/compact", "big"), rig.typedTexts)
        assertEquals(CompactionFailure.StillTooLong, rig.state.compactionFailure)
    }

    @Test
    fun aLaterErrorAfterAnAnswerIsANewOne() {
        val rig = compactingRig()
        rig.shows(TranscriptItem::Compaction)
        rig.pass(settle)
        rig.arrives()
        rig.showsPrompt("big")
        rig.shows { TranscriptItem.Reply(it, "done") }
        rig.failsFor("big")
        rig.pass(own + settle)
        assertEquals(listOf("/compact", "big", "/compact"), rig.typedTexts)
    }

    @Test
    fun aFailedCompactionLeavesTheMessageToThePerson() {
        val rig = compactingRig()
        rig.turn(TurnState.Working)
        rig.turn(TurnState.Idle)
        rig.pass(PromptLimits.COMPACTION_IDLE_MILLIS)
        assertEquals(CompactionFailure.Unfinished, rig.state.compactionFailure)
        assertEquals(NotSentReason.CompactionFailed, rig.state.items.single().notSent)
        rig.pass(60_000)
        assertEquals(listOf("/compact"), rig.typedTexts)
    }

    @Test
    fun aCompactionThatIsSlowToShowIsNotGivenUpEarly() {
        val rig = compactingRig()
        rig.pass(PromptLimits.COMPACTION_START_MILLIS - 1)
        assertEquals(PromptDelivery.Held, rig.state.items.single().delivery)
        rig.pass(1)
        assertEquals(NotSentReason.CompactionFailed, rig.state.items.single().notSent)
    }

    @Test
    fun textAProgramWroteIsNeverSentAgain() {
        val rig = OutboxRig()
        rig.showsPrompt("typed earlier")
        rig.shows { TranscriptItem.Notice(it, NoticeVariant.Task) }
        rig.fails()
        rig.pass(own + settle)
        assertEquals(listOf("/compact"), rig.typedTexts)
        rig.arrives()
        assertTrue(rig.state.items.isEmpty())
    }

    @Test
    fun aPictureSentAsDataIsNotRepeatedWithoutIt() {
        val rig = OutboxRig()
        rig.shows { TranscriptItem.Prompt(it, "look [Image #1]", 1, emptyList(), emptyList()) }
        rig.fails()
        rig.pass(own)
        assertEquals(listOf(PromptKind.Compaction), rig.state.items.map { it.kind })
    }

    @Test
    fun movingOnBeforeTheWaitEndsCancelsIt() {
        val rig = OutboxRig()
        rig.failsFor("big")
        rig.showsPrompt("something shorter")
        rig.pass(60_000)
        assertEquals(emptyList(), rig.typedTexts)
    }

    @Test
    fun heldMessagesWaitForTheCompactionAndTheFailedMessage() {
        val rig = OutboxRig(TurnState.Working)
        rig.hold("later")
        rig.failsFor("big")
        rig.pass(own + settle)
        rig.arrives()
        rig.shows(TranscriptItem::Compaction)
        rig.pass(settle)
        assertEquals(listOf("/compact", "big"), rig.typedTexts)
        assertEquals(listOf("big", "text later"), rig.state.items.map { it.text })
    }

    @Test
    fun removingTheWaitingCompactionLeavesTheMessageToThePerson() {
        val rig = OutboxRig()
        rig.failsFor("big")
        rig.pass(own)
        rig.on(OutboxEvent.Connected(false))
        rig.on(OutboxEvent.Remove(rig.state.items.first().id))
        assertEquals(NotSentReason.CompactionFailed, rig.state.items.single().notSent)
    }

    @Test
    fun aRequestedCompactionIsHeldOnceAndRunsWhenTheTurnEnds() {
        val rig = OutboxRig(TurnState.Working)
        rig.send("c1", "/compact")
        rig.send("c2", " /compact ")
        assertEquals(1, rig.state.items.size)
        assertEquals(emptyList(), rig.typedTexts)
        rig.turn(TurnState.Idle)
        rig.pass(settle)
        assertEquals(listOf("/compact"), rig.typedTexts)
        rig.arrives()
        assertTrue(rig.state.items.isEmpty(), "a compaction has no bubble")
        assertEquals(QueueBlock.Compacting, rig.state.queueBlock)
    }

    @Test
    fun theComputersOwnCompactionAnswersAWaitingRequest() {
        val rig = OutboxRig(TurnState.Working)
        rig.send("c", "/compact")
        rig.shows(TranscriptItem::Compaction)
        rig.turn(TurnState.Idle)
        rig.pass(60_000)
        assertEquals(emptyList(), rig.typedTexts)
    }

    @Test
    fun aMessageNeverOvertakesACompactionThatIsAboutToRun() {
        val rig = OutboxRig(TurnState.Unknown)
        rig.send("c", "/compact")
        rig.turn(TurnState.Idle)
        rig.send("early")
        assertEquals(emptyList(), rig.typedTexts, "the session just woke up for the compaction")
        rig.pass(settle)
        rig.send("while typing")
        assertEquals(listOf("/compact"), rig.typedTexts)
        rig.arrives()
        rig.send("while running")
        rig.turn(TurnState.Working)
        rig.pass(60_000)
        assertEquals(listOf("/compact"), rig.typedTexts)
        rig.shows(TranscriptItem::Compaction)
        rig.turn(TurnState.Idle)
        rig.pass(settle)
        assertEquals(listOf("/compact", "text early"), rig.typedTexts)
    }

    @Test
    fun aRunningTurnHoldsTheCompactionAndTheMessageBehindIt() {
        val rig = OutboxRig(TurnState.Working)
        rig.send("c", "/compact")
        rig.send("now")
        rig.pass(60_000)
        assertEquals(emptyList(), rig.typedTexts)
        rig.turn(TurnState.Idle)
        rig.pass(settle)
        assertEquals(listOf("/compact"), rig.typedTexts)
    }

    @Test
    fun aCompactionThatWaitsForThePersonHoldsNothingBack() {
        val rig = OutboxRig()
        rig.send("c", "/compact")
        rig.on(OutboxEvent.Impossible("c"))
        rig.send("a")
        assertEquals(listOf("/compact", "text a"), rig.typedTexts)
    }
}
