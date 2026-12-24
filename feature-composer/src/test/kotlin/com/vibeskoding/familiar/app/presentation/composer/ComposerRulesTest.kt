package com.vibeskoding.familiar.app.presentation.composer

import com.vibeskoding.familiar.app.presentation.composer.ComposerControl.Queue
import com.vibeskoding.familiar.app.presentation.composer.ComposerControl.Send
import com.vibeskoding.familiar.app.presentation.composer.ComposerControl.Stop
import com.vibeskoding.familiar.core.compose.OutboxState
import com.vibeskoding.familiar.core.compose.OutgoingPrompt
import com.vibeskoding.familiar.core.compose.PromptDelivery
import com.vibeskoding.familiar.core.compose.PromptKind
import com.vibeskoding.familiar.core.session.TurnState
import com.vibeskoding.familiar.host.terminal.TypeError
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class ComposerRulesTest {
    private fun controls(turn: TurnState, hasText: Boolean, connected: Boolean = true) =
        composerControls(OutboxState(turn = turn, connected = connected), hasText)

    @Test
    fun offersWhatTheSessionTakes() {
        assertEquals(setOf(Send), controls(TurnState.Idle, hasText = true))
        assertEquals(setOf(Send), controls(TurnState.Idle, hasText = false))
        assertEquals(setOf(Stop, Queue), controls(TurnState.Working, hasText = true))
        assertEquals(setOf(Stop), controls(TurnState.Working, hasText = false))
        for (turn in listOf(TurnState.WaitingForPerson, TurnState.Compacting, TurnState.Unknown)) {
            assertEquals(setOf(Queue), controls(turn, hasText = true), turn.name)
        }
        for (turn in TurnState.entries) {
            assertEquals(setOf(Send), controls(turn, hasText = true, connected = false), "offline, $turn")
        }
        assertEquals(setOf(Send), composerControls(OutboxState(connected = true, asleep = true), hasText = true))
    }

    @Test
    fun aStopOnAnUnknownVersionHasItsOwnReason() {
        assertEquals(ComposerNote.StopUnknown, noteOf(TypeError.UnknownScreen))
        for (error in listOf(TypeError.NotAtPrompt, TypeError.Uncertain, TypeError.HeldElsewhere)) {
            assertEquals(ComposerNote.StopFailed, noteOf(error), "$error")
        }
    }

    @Test
    fun aMessageOnItsWayCannotBeChanged() {
        fun actions(delivery: PromptDelivery, writing: Boolean = false, kind: PromptKind = PromptKind.Message) =
            promptActions(OutgoingPrompt("a", "a", delivery = delivery, kind = kind), writing)
        assertEquals(
            listOf(PromptAction.SendNow, PromptAction.Edit, PromptAction.Remove),
            actions(PromptDelivery.Held),
        )
        assertEquals(listOf(PromptAction.Remove), actions(PromptDelivery.Held, kind = PromptKind.Compaction))
        assertEquals(emptyList(), actions(PromptDelivery.Sending))
        assertEquals(listOf(PromptAction.Cancel), actions(PromptDelivery.Sending, writing = true))
        assertEquals(emptyList(), actions(PromptDelivery.Sent))
        assertEquals(
            listOf(PromptAction.Retry, PromptAction.Edit, PromptAction.Remove),
            actions(PromptDelivery.NotSent),
        )
        assertEquals(
            listOf(PromptAction.Retry, PromptAction.Remove),
            actions(PromptDelivery.NotSent, kind = PromptKind.Compaction),
        )
    }

    @Test
    fun enterFollowsTheSetting() {
        fun sends(enterSends: Boolean, shift: Boolean = false, ctrl: Boolean = false, composing: Boolean = false) =
            EnterPress(shift, ctrl, composing).sends(enterSends)
        assertEquals(true, sends(enterSends = true))
        assertEquals(true, sends(enterSends = true, ctrl = true))
        assertEquals(false, sends(enterSends = true, shift = true))
        assertEquals(false, sends(enterSends = false))
        assertEquals(true, sends(enterSends = false, shift = true))
        assertEquals(true, sends(enterSends = false, ctrl = true))
        for (setting in listOf(true, false)) {
            assertEquals(false, sends(setting, shift = true, ctrl = true, composing = true))
        }
    }
}
