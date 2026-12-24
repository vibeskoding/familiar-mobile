package com.vibeskoding.familiar.app.presentation.sessions

import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.session.SessionListError

/** Why the newest list is missing although the computer is connected. */
sealed interface ListProblem {
    data object NoCommand : ListProblem

    data class CommandFailed(val exitCode: Int, val message: String) : ListProblem

    data object NotAList : ListProblem

    data object TooSlow : ListProblem
}

internal fun problemOf(error: SessionListError): ListProblem = when (error) {
    SessionListError.CommandNotFound -> ListProblem.NoCommand

    is SessionListError.CommandFailed -> ListProblem.CommandFailed(error.exitCode, error.message)

    SessionListError.UnexpectedOutput -> ListProblem.NotAList

    is SessionListError.Transport -> when (error.cause) {
        HostError.TimedOut -> ListProblem.TooSlow

        HostError.NotConnected, is HostError.Failed, is HostError.NotFound, is HostError.Rejected,
        is HostError.Unsupported,
        -> ListProblem.NotAList
    }
}
