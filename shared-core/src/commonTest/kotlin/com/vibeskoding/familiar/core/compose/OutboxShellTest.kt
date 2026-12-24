package com.vibeskoding.familiar.core.compose

import com.vibeskoding.familiar.core.session.TurnState
import kotlin.test.Test
import kotlin.test.assertEquals

class OutboxShellTest {
    private fun OutboxRig.command(id: String, text: String) =
        on(OutboxEvent.Send(OutgoingPrompt(id, text, kind = PromptKind.Shell, createdAtMillis = now)))

    @Test
    fun aCommandIsTypedWithItsMarkWhenTheSessionIsFree() {
        val rig = OutboxRig()
        rig.command("a", "git status")
        assertEquals(listOf("!git status"), rig.typedTexts)
    }

    @Test
    fun aRunningTurnIsNeverInterruptedByACommand() {
        val rig = OutboxRig(TurnState.Working)
        rig.command("a", "make")
        rig.on(OutboxEvent.SendNow("a"))
        rig.pass(PromptLimits.CONFIRM_MILLIS)
        assertEquals(emptyList(), rig.typedTexts)
        rig.turn(TurnState.Idle)
        rig.pass(PromptLimits.SETTLE_MILLIS)
        assertEquals(listOf("!make"), rig.typedTexts)
    }

    @Test
    fun aCommandNeverWaitsForAConnection() {
        val offline = OutboxRig(connected = false)
        offline.command("a", "make")
        val cut = OutboxRig(TurnState.Working)
        cut.command("a", "make")
        cut.on(OutboxEvent.Connected(false))
        for (rig in listOf(offline, cut)) {
            rig.on(OutboxEvent.Connected(true))
            rig.turn(TurnState.Working)
            rig.turn(TurnState.Idle)
            rig.pass(PromptLimits.CONFIRM_MILLIS)
            assertEquals(emptyList(), rig.typedTexts)
            rig.on(OutboxEvent.SendNow("a"))
            assertEquals(listOf("!make"), rig.typedTexts)
        }
    }

    @Test
    fun aRestartLeavesACommandToThePerson() {
        val held = listOf(PromptKind.Shell, PromptKind.Message).map { OutgoingPrompt(it.name, "x", kind = it) }
        val holds = Outbox.restore(held, CompactionWatch.NO_RECORD).items.map { it.hold }
        assertEquals(listOf(PromptHold.Person, PromptHold.Turn), holds)
    }
}
