package com.vibeskoding.familiar.core.compose

import com.vibeskoding.familiar.core.session.TurnState
import com.vibeskoding.familiar.core.transcript.NoticeVariant
import com.vibeskoding.familiar.core.transcript.TranscriptItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OutboxTest {
    @Test
    fun sendsAtOnceWhenIdleAndLeavesWhenTheTranscriptShowsIt() {
        val rig = OutboxRig()
        rig.send("a", "hello")
        assertEquals(listOf("hello"), rig.typedTexts)
        assertEquals(PromptDelivery.Sending, rig.state.items.single().delivery)
        rig.arrives()
        assertEquals(PromptDelivery.Sent, rig.state.items.single().delivery)
        rig.showsPrompt("hello")
        assertTrue(rig.state.items.isEmpty())
    }

    @Test
    fun sendsIntoARunningTurnButHoldsWhatIsQueued() {
        val rig = OutboxRig(TurnState.Working)
        rig.hold("held")
        rig.send("now")
        rig.pass(60_000)
        assertEquals(listOf("text now"), rig.typedTexts)
        assertEquals(QueueBlock.Working, rig.state.queueBlock)
    }

    @Test
    fun neverTypesWhileAnythingBlocks() {
        val blocked = listOf(TurnState.WaitingForPerson, TurnState.Compacting, TurnState.Unknown)
        for (turn in blocked) {
            val rig = OutboxRig(turn)
            rig.send("a")
            rig.on(OutboxEvent.SendNow("a"))
            rig.pass(60_000)
            assertEquals(emptyList(), rig.typedTexts, turn.name)
            assertEquals(PromptDelivery.Held, rig.state.items.single().delivery, turn.name)
        }
    }

    @Test
    fun offlineMessagesGoInOrderOnceAfterReconnecting() {
        repeat(20) {
            val rig = OutboxRig(connected = false)
            rig.send("a")
            rig.send("b")
            rig.pass(60_000)
            assertEquals(emptyList(), rig.typedTexts)
            rig.on(OutboxEvent.Connected(true))
            rig.pass(60)
            rig.on(OutboxEvent.Connected(false))
            rig.on(OutboxEvent.Connected(true))
            rig.pass(PromptLimits.SETTLE_MILLIS)
            assertEquals(listOf("text a"), rig.typedTexts)
            rig.arrives()
            rig.pass(5_000)
            assertEquals(1, rig.typed.size, "the next waits for the first to show")
            rig.showsPrompt("text a")
            rig.pass(PromptLimits.SETTLE_MILLIS)
            assertEquals(listOf("text a", "text b"), rig.typedTexts)
        }
    }

    @Test
    fun oneHeldMessageGoesForEachTurn() {
        val rig = OutboxRig(TurnState.Working)
        listOf("a", "b", "c").forEach { rig.hold(it) }
        rig.turn(TurnState.Idle)
        rig.pass(PromptLimits.SETTLE_MILLIS)
        rig.arrives()
        rig.showsPrompt("text a")
        rig.turn(TurnState.Working)
        rig.pass(60_000)
        assertEquals(listOf("text a"), rig.typedTexts)
        rig.turn(TurnState.Idle)
        rig.pass(PromptLimits.SETTLE_MILLIS - 1)
        assertEquals(1, rig.typed.size)
        rig.pass(1)
        assertEquals(listOf("text a", "text b"), rig.typedTexts)
    }

    @Test
    fun nothingTypedPutsItBackAndTriesAgainWithGrowingPauses() {
        val rig = OutboxRig()
        rig.send("a")
        rig.on(OutboxEvent.Refused("a"))
        assertEquals(PromptDelivery.Held, rig.state.items.single().delivery)
        rig.pass(PromptLimits.RETRY_FIRST_MILLIS - 1)
        assertEquals(1, rig.typed.size)
        rig.pass(1)
        assertEquals(2, rig.typed.size)
        rig.on(OutboxEvent.Refused("a"))
        rig.pass(2 * PromptLimits.RETRY_FIRST_MILLIS - 1)
        assertEquals(2, rig.typed.size)
        rig.pass(1)
        assertEquals(3, rig.typed.size)
    }

    @Test
    fun anUncertainMessageIsNeverSentAgainByItself() {
        val rig = OutboxRig()
        rig.send("a")
        rig.on(OutboxEvent.Uncertain("a"))
        rig.on(OutboxEvent.Connected(false))
        rig.on(OutboxEvent.Connected(true))
        rig.turn(TurnState.Working)
        rig.turn(TurnState.Idle)
        rig.pass(PromptLimits.HOLD_MILLIS * 2)
        assertEquals(1, rig.typed.size)
        assertEquals(NotSentReason.Unconfirmed, rig.state.items.single().notSent)
        rig.showsPrompt("text a")
        assertTrue(rig.state.items.isEmpty(), "it had arrived after all")
    }

    @Test
    fun aTypedMessageThatNeverShowsWaitsForThePerson() {
        val rig = OutboxRig()
        rig.send("a")
        rig.arrives()
        rig.pass(PromptLimits.CONFIRM_MILLIS - 1)
        assertEquals(PromptDelivery.Sent, rig.state.items.single().delivery)
        rig.pass(1)
        assertEquals(NotSentReason.Unconfirmed, rig.state.items.single().notSent)
        rig.on(OutboxEvent.SendNow("a"))
        assertEquals(2, rig.typed.size, "Retry is the person's act")
    }

    @Test
    fun aMessageTypedIntoALongTurnIsNotGivenUp() {
        val rig = OutboxRig(TurnState.Working)
        rig.send("a")
        rig.arrives()
        rig.pass(10 * PromptLimits.CONFIRM_MILLIS)
        assertEquals(PromptDelivery.Sent, rig.state.items.single().delivery)
    }

    @Test
    fun aLateAnswerOfTheKeysDoesNotBringADeliveredMessageBack() {
        val answers = listOf(OutboxEvent.Typed("a"), OutboxEvent.Refused("a"), OutboxEvent.Uncertain("a"))
        for (answer in answers) {
            val rig = OutboxRig()
            rig.send("a")
            rig.showsPrompt("text a")
            rig.on(answer)
            rig.pass(PromptLimits.HOLD_MILLIS)
            assertEquals(1, rig.typed.size, "$answer")
            assertTrue(rig.state.items.isEmpty(), "$answer")
        }
    }

    @Test
    fun aHeldMessageExpiresAfterADayAndCanStillBeSent() {
        val rig = OutboxRig(connected = false)
        rig.send("a")
        rig.pass(PromptLimits.HOLD_MILLIS)
        assertEquals(PromptDelivery.Held, rig.state.items.single().delivery)
        rig.pass(1)
        assertEquals(NotSentReason.Expired, rig.state.items.single().notSent)
        rig.on(OutboxEvent.SendNow("a"))
        rig.pass(1_000)
        assertEquals(PromptDelivery.Held, rig.state.items.single().delivery, "sent again offline, it waits anew")
        rig.on(OutboxEvent.Connected(true))
        rig.pass(PromptLimits.SETTLE_MILLIS)
        assertEquals(listOf("text a"), rig.typedTexts)
    }

    @Test
    fun editAndRemoveTouchOnlyWhatIsNotOnItsWay() {
        val rig = OutboxRig(TurnState.Working)
        rig.hold("a")
        rig.on(OutboxEvent.Edit("a", "better"))
        rig.on(OutboxEvent.Edit("a", "  "))
        assertEquals("better", rig.state.items.single().text)
        rig.on(OutboxEvent.SendNow("a"))
        rig.on(OutboxEvent.SendNow("a"))
        rig.on(OutboxEvent.Edit("a", "too late"))
        rig.on(OutboxEvent.Remove("a"))
        assertEquals(listOf("better"), rig.typedTexts)
        assertEquals("better", rig.state.items.single().text)
        rig.hold("b")
        rig.on(OutboxEvent.Remove("b"))
        assertEquals(listOf("a"), rig.state.items.map { it.id })
    }

    @Test
    fun blankTextIsNoMessageAndAnyLengthIsOne() {
        val rig = OutboxRig()
        rig.send("blank", " \n\t")
        assertTrue(rig.state.items.isEmpty())
        val huge = "x".repeat(1 shl 20)
        rig.send("huge", huge)
        assertEquals(huge, rig.typedTexts.single())
        rig.on(OutboxEvent.Send(OutgoingPrompt("file", "", listOf("/tmp/a b.png"), createdAtMillis = rig.now)))
        assertEquals("""@"/tmp/a b.png"""", rig.typedTexts.last())
    }

    @Test
    fun anImpossibleMessageKeepsItsPlaceAndBlocksWhatIsBehindIt() {
        val rig = OutboxRig()
        rig.send("a")
        rig.on(OutboxEvent.Impossible("a"))
        rig.hold("b")
        rig.pass(60_000)
        assertEquals(1, rig.typed.size)
        assertEquals(QueueBlock.Person, rig.state.queueBlock)
        rig.on(OutboxEvent.Remove("a"))
        rig.pass(PromptLimits.SETTLE_MILLIS)
        assertEquals("text b", rig.typedTexts.last())
    }

    @Test
    fun restartNeverSendsWhatWasOnItsWay() {
        val items = PromptDelivery.entries.map { OutgoingPrompt(it.name, it.name, delivery = it) }
        val restored = Outbox.restore(items, handledRecord = 7)
        val unconfirmed = restored.items.filter { it.notSent == NotSentReason.Unconfirmed }.map { it.id }
        assertEquals(listOf("Sending", "Sent"), unconfirmed)
        assertEquals("Held", restored.next?.id)
        assertEquals(7, restored.compaction.handledRecord)
    }

    @Test
    fun oneRecordMarksEveryMessageItJoins() {
        val rig = OutboxRig(TurnState.Working)
        listOf("one", "two", "three").forEach {
            rig.send(it, it)
            rig.arrives()
        }
        rig.shows { TranscriptItem.Notice(it, NoticeVariant.Task) }
        rig.showsPrompt("something else")
        assertEquals(3, rig.state.items.size)
        rig.showsPrompt(listOf("one", "two", "", "three").joinToString("\n"))
        assertTrue(rig.state.items.isEmpty())
        assertEquals(3, rig.typed.size)
    }

    @Test
    fun anIdleSessionWithNothingToDoIsAtRest() {
        val rig = OutboxRig()
        assertTrue(rig.state.atRest)
        rig.send("a")
        rig.arrives()
        rig.showsPrompt("text a")
        assertEquals(false, rig.state.atRest, "its turn may fail and need a compaction")
        rig.pass(PromptLimits.CONFIRM_MILLIS)
        assertTrue(rig.state.atRest)
        assertNull(Outbox.step(rig.state, OutboxEvent.Tick, rig.now).tickAtMillis)
    }

    @Test
    fun whatOnlyThePersonCanMoveNeedsNoFollowing() {
        val rig = OutboxRig()
        rig.send("a")
        rig.on(OutboxEvent.Uncertain("a"))
        assertTrue(rig.state.atRest)
        rig.send("b")
        rig.on(OutboxEvent.Impossible("b"))
        rig.hold("c")
        assertTrue(rig.state.atRest, "c waits behind b")
        rig.on(OutboxEvent.Remove("b"))
        assertEquals(false, rig.state.atRest)
    }

    @Test
    fun knowsThePromptTheComputerMayHavePutBack() {
        val rig = OutboxRig(TurnState.Working)
        rig.showsPrompt("typed there")
        assertEquals("typed there", rig.state.unanswered)
        rig.shows(TranscriptItem::Interrupted)
        assertNull(rig.state.unanswered)
        rig.on(OutboxEvent.Send(OutgoingPrompt("a", "see", listOf("/f"), createdAtMillis = rig.now)))
        rig.showsPrompt("see")
        assertEquals(rig.typedTexts.last(), rig.state.unanswered, "the box holds what was typed")
        rig.shows { TranscriptItem.Reply(it, "ok") }
        assertNull(rig.state.unanswered)
    }
}
