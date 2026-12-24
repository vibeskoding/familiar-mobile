package com.vibeskoding.familiar.core.connection

import com.vibeskoding.familiar.core.fsm.Transition

/** What happens to the one connection of a computer. */
public sealed interface ConnectionEvent {
    /** An attempt starts. */
    public data object Dialled : ConnectionEvent

    /** Signed in at [atMillis] (epoch). */
    public data class SignedIn(val atMillis: Long) : ConnectionEvent

    /** An attempt failed or a live connection broke; the next try is at [retryAtMillis] (epoch). */
    public data class Lost(val retryAtMillis: Long) : ConnectionEvent

    /** Trying again would not help until something changes. */
    public data class Blocked(val reason: OfflineReason) : ConnectionEvent

    /** Nothing needs the connection now. */
    public data object Released : ConnectionEvent

    /** The person ended it. */
    public data object Closed : ConnectionEvent
}

/** The transitions of [ConnectionState]; pure and O(1). */
public object ConnectionTransition : Transition<ConnectionState, ConnectionEvent> {
    override fun next(state: ConnectionState, event: ConnectionEvent): ConnectionState = when (event) {
        ConnectionEvent.Dialled -> if (state is ConnectionState.Reconnecting) state else ConnectionState.Connecting
        is ConnectionEvent.SignedIn -> ConnectionState.Online(event.atMillis)
        is ConnectionEvent.Lost -> ConnectionState.Reconnecting(attemptsOf(state) + 1, event.retryAtMillis)
        is ConnectionEvent.Blocked -> ConnectionState.Offline(event.reason)
        ConnectionEvent.Released -> released(state)
        ConnectionEvent.Closed -> ConnectionState.Idle
    }

    private fun attemptsOf(state: ConnectionState): Int = when (state) {
        is ConnectionState.Reconnecting -> state.attempt

        is ConnectionState.Online, is ConnectionState.Offline, ConnectionState.Connecting, ConnectionState.Idle,
        ConnectionState.Suspended,
        -> 0
    }

    /** A connection that was failing did not go to sleep: the person has to see that the computer is out of reach. */
    private fun released(state: ConnectionState): ConnectionState = when (state) {
        ConnectionState.Idle, is ConnectionState.Offline -> state
        is ConnectionState.Reconnecting -> ConnectionState.Offline(OfflineReason.Unreachable)
        is ConnectionState.Online, ConnectionState.Connecting, ConnectionState.Suspended -> ConnectionState.Suspended
    }
}
