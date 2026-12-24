package com.vibeskoding.familiar.app.ui.composer

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.composer.R
import com.vibeskoding.familiar.app.presentation.composer.ComposerNote
import com.vibeskoding.familiar.app.presentation.composer.PromptAction
import com.vibeskoding.familiar.app.presentation.composer.SendTrouble
import com.vibeskoding.familiar.core.compose.CompactionFailure
import com.vibeskoding.familiar.core.compose.NotSentReason
import com.vibeskoding.familiar.core.compose.OutboxState
import com.vibeskoding.familiar.core.compose.OutgoingPrompt
import com.vibeskoding.familiar.core.compose.PromptBar
import com.vibeskoding.familiar.core.compose.PromptDelivery
import com.vibeskoding.familiar.core.compose.PromptHold
import com.vibeskoding.familiar.core.compose.PromptKind
import com.vibeskoding.familiar.core.compose.QueueBlock
import kotlin.math.roundToInt

/** What a message that is not in the transcript yet says about itself. */
@Composable
internal fun statusOf(prompt: OutgoingPrompt, outbox: OutboxState, share: Float?): String = when (prompt.delivery) {
    PromptDelivery.Held -> stringResource(waitingText(prompt, outbox))

    PromptDelivery.Sending ->
        if (share == null) {
            stringResource(R.string.composer_sending)
        } else {
            stringResource(R.string.composer_sending_share, (share * PERCENT).roundToInt())
        }

    PromptDelivery.Sent -> stringResource(R.string.composer_sent)

    PromptDelivery.NotSent -> stringResource(notSentText(prompt.notSent))
}

@StringRes
private fun waitingText(prompt: OutgoingPrompt, outbox: OutboxState): Int = when {
    prompt.hold == PromptHold.Person -> prompt.bar?.let(::textOf) ?: R.string.composer_held_for_you
    prompt.kind == PromptKind.Compaction && prompt != outbox.next -> R.string.composer_compacts_after_queue
    prompt.hold == PromptHold.Compaction -> R.string.composer_sends_after_compaction
    outbox.typingBlock == QueueBlock.Offline -> R.string.composer_sends_when_connected
    outbox.typingBlock == QueueBlock.Asleep -> R.string.composer_starting_session
    outbox.typingBlock == QueueBlock.Card -> R.string.composer_answer_first
    outbox.typingBlock == QueueBlock.Compacting -> R.string.composer_sends_after_compaction
    prompt.kind == PromptKind.Compaction -> R.string.composer_compacts_after_turn
    outbox.typingBlock == QueueBlock.Working && prompt == outbox.next -> R.string.composer_sends_after_turn
    else -> R.string.composer_queued
}

@StringRes
private fun notSentText(reason: NotSentReason?): Int = when (reason) {
    NotSentReason.Unconfirmed, null -> R.string.composer_unconfirmed
    NotSentReason.Expired -> R.string.composer_expired
    NotSentReason.CompactionFailed -> R.string.composer_not_sent_compaction
    NotSentReason.NotStarted -> R.string.composer_not_started
}

@StringRes
internal fun labelOf(action: PromptAction): Int = when (action) {
    PromptAction.SendNow -> R.string.composer_send_now
    PromptAction.Retry -> R.string.composer_retry
    PromptAction.Edit -> R.string.composer_edit
    PromptAction.Remove -> R.string.composer_remove
    PromptAction.Cancel -> R.string.composer_cancel_sending
}

@StringRes
internal fun textOf(note: ComposerNote): Int = when (note) {
    ComposerNote.Detached -> R.string.composer_detached
    ComposerNote.Queued -> R.string.composer_message_queued
    ComposerNote.ShellMark -> textOf(PromptBar.ShellCommand)
    ComposerNote.SideQuestion -> textOf(PromptBar.SideQuestion)
    ComposerNote.StopFailed -> R.string.composer_stop_failed
    ComposerNote.StopUnknown -> R.string.composer_stop_unknown
}

@StringRes
internal fun textOf(failure: CompactionFailure): Int = when (failure) {
    CompactionFailure.ComputerTried -> R.string.composer_compaction_failed
    CompactionFailure.SingleExchange -> R.string.composer_compaction_single
    CompactionFailure.StillTooLong -> R.string.composer_compaction_no_room
    CompactionFailure.Unfinished -> R.string.composer_compaction_unfinished
}

@StringRes
internal fun textOf(trouble: SendTrouble): Int = when (trouble) {
    SendTrouble.NotStored -> R.string.composer_not_stored
    SendTrouble.NotAtPrompt -> R.string.composer_not_at_prompt
    SendTrouble.TurnRuns -> R.string.composer_turn_runs
    SendTrouble.HeldElsewhere -> R.string.composer_held_elsewhere
    SendTrouble.UnknownScreen -> R.string.composer_unknown_screen
    SendTrouble.TypedElsewhere -> R.string.composer_typed_elsewhere
    SendTrouble.NothingToType -> R.string.composer_nothing_to_type
    SendTrouble.HostFailed -> R.string.composer_host_failed
    SendTrouble.FolderGone -> R.string.composer_folder_gone
    SendTrouble.RunsElsewhere -> R.string.composer_runs_elsewhere
    SendTrouble.CopyRemoved -> R.string.composer_copy_removed
    SendTrouble.CopyKept -> R.string.composer_copy_kept
    SendTrouble.StartFailed -> R.string.composer_start_failed
}

private const val PERCENT = 100

/** Why a text is not sent as a message. */
@StringRes
internal fun textOf(bar: PromptBar): Int = when (bar) {
    PromptBar.ShellCommand -> R.string.composer_shell_mark
    PromptBar.SideQuestion -> R.string.composer_side_question
}
