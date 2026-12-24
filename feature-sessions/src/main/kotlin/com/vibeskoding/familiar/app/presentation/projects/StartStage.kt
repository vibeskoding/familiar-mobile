package com.vibeskoding.familiar.app.presentation.projects

import com.vibeskoding.familiar.core.project.ProjectRef
import com.vibeskoding.familiar.core.session.BackgroundOff
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.session.NewSessionState
import com.vibeskoding.familiar.host.session.StartError
import com.vibeskoding.familiar.host.session.StartRequest

/** Where the start of a new session is, as the screen shows it. */
sealed interface StartStage {
    data object Ready : StartStage

    /** The prompt is held until the computer is connected. */
    data object Waiting : StartStage

    data object Starting : StartStage

    data class Failed(val problem: StartProblem) : StartStage

    /** [asksFirst] is true when only the session's own screen shows what it waits for, such as the trust question. */
    data class Started(val session: SessionRef, val asksFirst: Boolean) : StartStage
}

/** Why no new session is open. */
sealed interface StartProblem {
    data object NoPrompt : StartProblem

    data object FolderGone : StartProblem

    /** Nobody trusted the folder of [project] on its computer yet; its own question about that is in the terminal. */
    data class NotTrusted(val project: ProjectRef) : StartProblem

    /** The computer has no background sessions, for this [reason]. */
    data class NoBackground(val reason: BackgroundOff) : StartProblem

    /** The command on the computer said no, in these words. */
    data class Refused(val message: String) : StartProblem

    data object NotListed : StartProblem

    data object ConnectionFailed : StartProblem
}

internal fun stageOf(state: NewSessionState): StartStage = when (state) {
    NewSessionState.Idle -> StartStage.Ready
    is NewSessionState.Waiting -> StartStage.Waiting
    is NewSessionState.Starting -> StartStage.Starting
    is NewSessionState.Failed -> StartStage.Failed(problemOf(state.error, state.request))
    is NewSessionState.Started -> StartStage.Started(state.session, state.asksFirst)
}

private fun problemOf(error: StartError, request: StartRequest): StartProblem = when (error) {
    StartError.NoPrompt -> StartProblem.NoPrompt
    StartError.FolderGone -> StartProblem.FolderGone
    StartError.NotFound -> StartProblem.NotListed
    StartError.NotTrusted -> StartProblem.NotTrusted(ProjectRef(request.computerId, request.folder))
    is StartError.NoBackground -> StartProblem.NoBackground(error.reason)
    is StartError.Refused -> StartProblem.Refused(error.message)
    is StartError.Host -> StartProblem.ConnectionFailed
}
