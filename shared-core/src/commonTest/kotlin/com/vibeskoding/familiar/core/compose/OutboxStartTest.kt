package com.vibeskoding.familiar.core.compose

import com.vibeskoding.familiar.core.session.TurnState
import com.vibeskoding.familiar.core.transcript.TranscriptItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OutboxStartTest {
    private fun asleep(connected: Boolean = true) =
        OutboxRig(TurnState.Unknown, connected).apply { on(OutboxEvent.Asleep(true)) }

    private fun OutboxRig.wakes() {
        on(OutboxEvent.Woken)
        turn(TurnState.Idle)
        pass(PromptLimits.SETTLE_MILLIS)
    }

    private val OutboxRig.reasons get() = state.items.map { it.id to it.notSent }

    @Test
    fun severalMessagesShareOneStartAndGoInOrder() {
        val rig = asleep()
        rig.send("a")
        assertEquals(1, rig.starts)
        assertEquals(QueueBlock.Asleep, rig.state.queueBlock)
        rig.pass(100)
        rig.send("b")
        rig.pass(PromptLimits.CONFIRM_MILLIS)
        assertEquals(emptyList(), rig.typedTexts)
        rig.wakes()
        assertEquals(listOf("text a"), rig.typedTexts)
        rig.arrives()
        rig.showsPrompt("text a")
        rig.pass(PromptLimits.SETTLE_MILLIS)
        assertEquals(listOf("text a", "text b"), rig.typedTexts)
        assertEquals(1, rig.starts)
    }

    @Test
    fun nothingIsStartedWithoutAMessageOrForASessionThatRuns() {
        val rig = asleep()
        rig.pass(PromptLimits.HOLD_MILLIS)
        assertEquals(0, rig.starts)
        assertTrue(rig.state.atRest)
        val awake = OutboxRig()
        awake.send("a")
        assertEquals(0, awake.starts)
    }

    @Test
    fun aFailedStartWaitsForThePersonWhoCanTryAgain() {
        val rig = asleep()
        rig.send("a")
        rig.send("b")
        rig.on(OutboxEvent.NotWoken)
        val failed = listOf("a" to NotSentReason.NotStarted, "b" to NotSentReason.NotStarted)
        assertEquals(failed, rig.reasons)
        assertTrue(rig.state.atRest)
        rig.pass(PromptLimits.HOLD_MILLIS)
        assertEquals(1, rig.starts)
        rig.on(OutboxEvent.SendNow("a"))
        assertEquals(2, rig.starts)
        rig.wakes()
        assertEquals(listOf("text a"), rig.typedTexts)
        assertEquals("b" to NotSentReason.NotStarted, rig.reasons.last())
    }

    @Test
    fun offlineNothingIsStartedAndOneStartFollowsTheConnection() {
        val rig = asleep(connected = false)
        rig.send("a")
        rig.send("b")
        rig.pass(PromptLimits.CONFIRM_MILLIS)
        assertEquals(0, rig.starts)
        assertEquals(QueueBlock.Offline, rig.state.queueBlock)
        rig.on(OutboxEvent.Connected(true))
        assertEquals(1, rig.starts)
    }

    @Test
    fun aStartCutShortByTheConnectionIsTriedAgainOnceItIsBack() {
        val rig = asleep()
        rig.send("a")
        rig.on(OutboxEvent.Connected(false))
        rig.on(OutboxEvent.NotWoken)
        assertEquals(listOf("a" to null), rig.reasons)
        rig.on(OutboxEvent.Connected(true))
        assertEquals(2, rig.starts)
        rig.wakes()
        assertEquals(listOf("text a"), rig.typedTexts)
    }

    @Test
    fun aSessionThatEndsAgainBeforeItTookTheMessageIsNotStartedInACircle() {
        val rig = asleep()
        rig.send("a")
        rig.wakes()
        rig.on(OutboxEvent.Refused("a"))
        rig.on(OutboxEvent.Asleep(true))
        assertEquals(listOf("a" to NotSentReason.NotStarted), rig.reasons)
        rig.pass(PromptLimits.HOLD_MILLIS)
        assertEquals(1, rig.starts)
        rig.send("b")
        assertEquals(2, rig.starts)
    }

    @Test
    fun aRemovedFirstMessageLeavesTheStartToTheNext() {
        val rig = asleep()
        rig.send("a")
        rig.send("b")
        rig.on(OutboxEvent.Remove("a"))
        rig.wakes()
        assertEquals(listOf("text b"), rig.typedTexts)
        assertEquals(1, rig.starts)
    }

    @Test
    fun aCompactionStartsTheSessionAndTheNextMessageWaitsForItsEnd() {
        val rig = asleep()
        rig.send("c", "/compact")
        rig.send("a")
        rig.wakes()
        assertEquals(listOf("/compact"), rig.typedTexts)
        rig.arrives()
        rig.turn(TurnState.Compacting)
        rig.pass(PromptLimits.SETTLE_MILLIS)
        assertEquals(1, rig.typed.size)
        rig.shows { TranscriptItem.Compaction(it) }
        rig.turn(TurnState.Idle)
        rig.pass(PromptLimits.CONFIRM_MILLIS)
        assertEquals(listOf("/compact", "text a"), rig.typedTexts)
    }

    @Test
    fun aCompactionThatCouldNotStartDoesNotSwallowTheNextOne() {
        val rig = asleep()
        rig.send("c", "/compact")
        rig.on(OutboxEvent.NotWoken)
        rig.send("d", "/compact")
        assertEquals(listOf("c", "d"), rig.state.items.map { it.id })
        assertEquals(2, rig.starts)
    }

    @Test
    fun aRestartDuringTheStartMayStartItAgain() {
        val rig = asleep()
        rig.send("a")
        val restored = Outbox.restore(rig.state.items, CompactionWatch.NO_RECORD)
        assertEquals(PromptHold.Turn, restored.items.single().hold)
    }
}
