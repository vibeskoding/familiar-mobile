package com.vibeskoding.familiar.host.connection

import com.vibeskoding.familiar.core.connection.ConnectionEvent
import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.connection.ConnectionTransition
import com.vibeskoding.familiar.core.connection.OfflineReason
import com.vibeskoding.familiar.core.fsm.StateMachine
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.transport.ConnectError
import com.vibeskoding.familiar.host.transport.HostTimings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

/** What every connection of the pool shares: its lifetime, the clock and the source of jitter. */
public class ConnectionRuntime(public val scope: CoroutineScope, public val now: () -> Long, public val random: Random)

/**
 * Keeps the one connection to a computer: [dial]s, waits for its end and dials again (pattern: FSM with sealed states).
 * At most one job runs at a time and it alone owns the link, so stopping the job always closes the connection.
 */
internal class ComputerConnection(
    private val runtime: ConnectionRuntime,
    private val hasNetwork: () -> Boolean,
    private val dial: suspend () -> Outcome<OwnedLink, ConnectError>,
) {
    private val machine =
        StateMachine<ConnectionState, ConnectionEvent>(ConnectionState.Idle, ConnectionTransition)
    private val live = MutableStateFlow<OwnedLink?>(null)
    private val lastProblem = MutableStateFlow<ConnectError?>(null)
    private val control = Mutex()
    private var job: Job? = null

    val state: StateFlow<ConnectionState> = machine.state

    /** Why the last attempt failed; `null` once signed in. */
    val problem: StateFlow<ConnectError?> = lastProblem.asStateFlow()

    /** The live link, waiting for a running attempt for as long as one attempt may take. */
    suspend fun link(): Outcome<HostLink, HostError> {
        if (state.value !is ConnectionState.Offline) {
            control.withLock { ensureRunning() }
            withTimeoutOrNull(HostTimings.signIn) { state.first { !it.isTrying() } }
        }
        return live.value?.let { Outcome.Success(it) } ?: Outcome.Failure(HostError.NotConnected)
    }

    /** Dials now unless the connection is live; a running pause or attempt is given up. */
    suspend fun dialNow() = control.withLock {
        if (state.value !is ConnectionState.Online) {
            job?.cancelAndJoin()
            ensureRunning()
        }
    }

    /** The phone moved to another network: a link that no longer answers is replaced at once (US-007.3). */
    suspend fun onNetworkChanged() {
        val link = live.value
        when {
            link == null -> if (state.value.isWanted()) dialNow()
            !link.answers(HostTimings.probe) -> replace(link)
        }
    }

    /** There is no network: nothing can answer, so nothing is tried until one is back. */
    suspend fun onNetworkLost() {
        if (state.value.isWanted()) stop(ConnectionEvent.Blocked(OfflineReason.NoNetwork))
    }

    /** Ends the connection; [event] says why. */
    suspend fun stop(event: ConnectionEvent): Unit = control.withLock {
        job?.cancelAndJoin()
        machine.dispatch(event)
    }

    private suspend fun replace(dead: OwnedLink) = control.withLock {
        if (live.value === dead) {
            job?.cancelAndJoin()
            machine.dispatch(ConnectionEvent.Lost(runtime.now()))
            ensureRunning()
        }
    }

    /** Call only while holding [control]. */
    private fun ensureRunning() {
        if (job?.isActive == true) return
        machine.dispatch(ConnectionEvent.Dialled)
        job = runtime.scope.launch { keep() }
    }

    private suspend fun keep() {
        while (hasNetwork()) {
            val error = attempt()
            lastProblem.value = error
            val block = blockOf(error)
            if (block != null) {
                machine.dispatch(ConnectionEvent.Blocked(block))
                return
            }
            val failures = (state.value as? ConnectionState.Reconnecting)?.attempt ?: 0
            val pause = HostTimings.retryPause(failures + 1, runtime.random).inWholeMilliseconds
            machine.dispatch(ConnectionEvent.Lost(runtime.now() + pause))
            delay(pause.milliseconds)
        }
        machine.dispatch(ConnectionEvent.Blocked(OfflineReason.NoNetwork))
    }

    /** One attempt and, when it succeeds, the whole life of the link; returns why it is over. */
    private suspend fun attempt(): ConnectError = when (val dialled = dial()) {
        is Outcome.Failure -> dialled.error

        is Outcome.Success -> {
            hold(dialled.value)
            ConnectError.Interrupted
        }
    }

    private suspend fun hold(link: OwnedLink) {
        try {
            live.value = link
            lastProblem.value = null
            machine.dispatch(ConnectionEvent.SignedIn(runtime.now()))
            link.awaitEnd()
        } finally {
            live.value = null
            withContext(NonCancellable) { link.close() }
        }
    }

    private fun blockOf(error: ConnectError): OfflineReason? = when (error) {
        ConnectError.SignInRefused, ConnectError.PhoneKeyUnavailable -> OfflineReason.SignInRefused

        is ConnectError.UnverifiedIdentity, is ConnectError.IdentityChanged -> OfflineReason.IdentityNotTrusted

        is ConnectError.NoSafeAlgorithm -> OfflineReason.Incompatible

        // NotSsh is often the sign-in page of a public Wi-Fi, which goes away by itself.
        ConnectError.UnknownName, ConnectError.Refused, ConnectError.TimedOut, ConnectError.NoRoute,
        ConnectError.NotSsh, ConnectError.Interrupted,
        -> null
    }
}

private fun ConnectionState.isTrying(): Boolean = when (this) {
    ConnectionState.Connecting, is ConnectionState.Reconnecting -> true
    ConnectionState.Idle, is ConnectionState.Online, is ConnectionState.Offline, ConnectionState.Suspended -> false
}

/** Whether a new network should bring the connection back; what only the person can solve stays as it is. */
internal fun ConnectionState.isWanted(): Boolean = when (this) {
    ConnectionState.Connecting, is ConnectionState.Reconnecting, is ConnectionState.Online -> true
    is ConnectionState.Offline -> reason == OfflineReason.NoNetwork || reason == OfflineReason.Unreachable
    ConnectionState.Idle, ConnectionState.Suspended -> false
}
