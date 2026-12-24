package com.vibeskoding.familiar.app.presentation.composer

import com.vibeskoding.familiar.core.compose.OutboxState
import com.vibeskoding.familiar.core.compose.Typing
import com.vibeskoding.familiar.host.composer.OutboxView
import com.vibeskoding.familiar.host.composer.SendProblem
import com.vibeskoding.familiar.host.session.WakeError
import com.vibeskoding.familiar.host.terminal.TypeError

/** Why the last message was not typed, when the state of the message does not say it. */
internal enum class SendTrouble {
    NotStored,
    NotAtPrompt,
    TurnRuns,
    HeldElsewhere,
    UnknownScreen,
    TypedElsewhere,
    NothingToType,
    HostFailed,
    FolderGone,
    RunsElsewhere,
    CopyRemoved,
    CopyKept,
    StartFailed,
}

/** The message box and the messages on their way as the screen shows them. */
internal data class ComposerState(
    val outbox: OutboxState = OutboxState(),
    val typing: Typing? = null,
    val trouble: SendTrouble? = null,
)

internal fun OutboxView.toState(): ComposerState = ComposerState(outbox, typing, problem?.let(::troubleOf))

private fun troubleOf(problem: SendProblem): SendTrouble? = when (problem) {
    SendProblem.NotStored -> SendTrouble.NotStored

    is SendProblem.Refused -> when (problem.error) {
        TypeError.NotAtPrompt -> SendTrouble.NotAtPrompt
        TypeError.TurnRuns -> SendTrouble.TurnRuns
        TypeError.HeldElsewhere -> SendTrouble.HeldElsewhere
        TypeError.UnknownScreen -> SendTrouble.UnknownScreen
        is TypeError.TypedElsewhere -> SendTrouble.TypedElsewhere
        TypeError.NothingToType -> SendTrouble.NothingToType
        is TypeError.Host -> SendTrouble.HostFailed
        TypeError.NotOffered, is TypeError.PassesLooserMode, TypeError.Uncertain -> null
    }

    is SendProblem.NotStarted -> when (val error = problem.error) {
        WakeError.FolderGone -> SendTrouble.FolderGone
        WakeError.HeldElsewhere -> SendTrouble.RunsElsewhere
        is WakeError.Copied -> if (error.isRemoved) SendTrouble.CopyRemoved else SendTrouble.CopyKept
        is WakeError.Host -> SendTrouble.StartFailed
    }
}
