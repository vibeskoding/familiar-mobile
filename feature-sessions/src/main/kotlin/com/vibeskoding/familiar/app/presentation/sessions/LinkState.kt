package com.vibeskoding.familiar.app.presentation.sessions

import com.vibeskoding.familiar.core.fsm.FsmState
import com.vibeskoding.familiar.core.fsm.Transition
import com.vibeskoding.familiar.host.transport.ConnectError

/** The connection to the computer on screen (pattern: FSM with sealed states, architecture section 6.1). */
sealed interface LinkState : FsmState {
    /** Opening the connection; [failures] in a row came before, and the computer refused the key [refusals] times. */
    data class Connecting(val failures: Int = 0, val refusals: Int = 0) : LinkState

    /** Signed in. */
    data object Online : LinkState

    /** The connection could not be opened or broke; the app tries again by itself. */
    data class Retrying(val cause: ConnectError, val failures: Int) : LinkState

    /** Trying again would not help: the user has to do or decide something first. */
    data class NeedsUser(val cause: ConnectError, val refusals: Int) : LinkState
}

/** What happens to a connection. */
sealed interface LinkEvent {
    data object Dialled : LinkEvent

    data object SignedIn : LinkEvent

    /** Opening failed, or an open connection was lost. */
    data class Failed(val cause: ConnectError) : LinkEvent
}

/** The transitions of [LinkState]; pure and O(1). */
object LinkTransition : Transition<LinkState, LinkEvent> {
    override fun next(state: LinkState, event: LinkEvent): LinkState = when (event) {
        LinkEvent.Dialled -> LinkState.Connecting(failuresOf(state), refusalsOf(state))
        LinkEvent.SignedIn -> LinkState.Online
        is LinkEvent.Failed -> afterFailure(state, event.cause)
    }

    private fun afterFailure(state: LinkState, cause: ConnectError): LinkState = when (cause) {
        ConnectError.SignInRefused -> LinkState.NeedsUser(cause, refusalsOf(state) + 1)

        ConnectError.PhoneKeyUnavailable, is ConnectError.UnverifiedIdentity, is ConnectError.IdentityChanged,
        is ConnectError.NoSafeAlgorithm,
        -> LinkState.NeedsUser(cause, refusalsOf(state))

        ConnectError.UnknownName, ConnectError.Refused, ConnectError.TimedOut, ConnectError.NoRoute,
        ConnectError.NotSsh, ConnectError.Interrupted,
        -> LinkState.Retrying(cause, failuresOf(state) + 1)
    }

    private fun failuresOf(state: LinkState): Int = when (state) {
        is LinkState.Connecting -> state.failures
        is LinkState.Retrying -> state.failures
        is LinkState.NeedsUser, LinkState.Online -> 0
    }

    private fun refusalsOf(state: LinkState): Int = when (state) {
        is LinkState.Connecting -> state.refusals
        is LinkState.NeedsUser -> state.refusals
        is LinkState.Retrying, LinkState.Online -> 0
    }
}
