package com.vibeskoding.familiar.app.presentation.composer

import com.vibeskoding.familiar.core.compose.OutboxState
import com.vibeskoding.familiar.core.compose.OutgoingPrompt
import com.vibeskoding.familiar.core.compose.PromptDelivery
import com.vibeskoding.familiar.core.compose.PromptKind
import com.vibeskoding.familiar.core.compose.QueueBlock
import com.vibeskoding.familiar.core.session.TurnState

/** The buttons at the end of the message box. */
internal enum class ComposerControl { Stop, Queue, Send }

/** What the box offers now (US-027.6, US-027.11, US-027.15). [Send] with an empty box is shown but does nothing. */
internal fun composerControls(outbox: OutboxState, hasText: Boolean): Set<ComposerControl> {
    val working = outbox.connected && outbox.turn == TurnState.Working
    return when (outbox.typingBlock) {
        // A sent message waits by itself for a connection and for the start of the session: there is nothing to choose.
        null, QueueBlock.Offline, QueueBlock.Asleep -> when {
            working && hasText -> setOf(ComposerControl.Stop, ComposerControl.Queue, ComposerControl.Send)
            working -> setOf(ComposerControl.Stop)
            else -> setOf(ComposerControl.Send)
        }

        QueueBlock.Unknown, QueueBlock.Working, QueueBlock.Card, QueueBlock.Compacting, QueueBlock.InFlight,
        QueueBlock.Person,
        -> setOf(if (hasText) ComposerControl.Queue else ComposerControl.Send)
    }
}

/** What the person can do with a message that is not in the transcript yet. */
internal enum class PromptAction { SendNow, Retry, Edit, Remove, Cancel }

/** The actions of [prompt]. [writing] is true while its keys are on their way and it can still be stopped. */
internal fun promptActions(prompt: OutgoingPrompt, writing: Boolean): List<PromptAction> = when (prompt.delivery) {
    PromptDelivery.Held ->
        if (prompt.kind == PromptKind.Compaction) {
            listOf(PromptAction.Remove)
        } else {
            listOf(PromptAction.SendNow, PromptAction.Edit, PromptAction.Remove)
        }

    PromptDelivery.Sending -> if (writing) listOf(PromptAction.Cancel) else emptyList()

    PromptDelivery.Sent -> emptyList()

    PromptDelivery.NotSent ->
        if (prompt.kind == PromptKind.Compaction) {
            listOf(PromptAction.Retry, PromptAction.Remove)
        } else {
            listOf(PromptAction.Retry, PromptAction.Edit, PromptAction.Remove)
        }
}
