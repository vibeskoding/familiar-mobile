package com.vibeskoding.familiar.app.presentation.sessions

import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.fsm.StateMachine
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.BoardSection
import com.vibeskoding.familiar.core.session.sessionBoard
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.computer.ComputerRepository
import com.vibeskoding.familiar.host.session.SessionListError
import com.vibeskoding.familiar.host.session.SessionSource
import com.vibeskoding.familiar.host.session.SessionSourceFactory
import com.vibeskoding.familiar.host.transport.ConnectError
import com.vibeskoding.familiar.host.transport.HostConnector
import com.vibeskoding.familiar.host.transport.HostTimings
import com.vibeskoding.familiar.host.transport.HostTransport
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.random.Random
import kotlin.time.Duration

/** The last list of a computer: its [sections], when it was read, and why the newest read failed, if it did. */
data class ListedSessions(
    val sections: List<BoardSection>? = null,
    val readAtMillis: Long? = null,
    val problem: SessionListError? = null,
)

/** Everything the sessions screen shows of one computer. */
data class SessionsState(val computer: Computer, val link: LinkState, val listed: ListedSessions)

/** Where the watcher gets its connection, its sessions and the pinned identity from. */
class SessionPorts(
    val connector: HostConnector,
    val sources: SessionSourceFactory,
    val computers: ComputerRepository,
)

/**
 * Keeps the session list of one computer live: connects, reads the list again and again, and reconnects by itself when
 * the link breaks. It works only while [watch] runs and holds nothing open afterwards.
 */
class SessionWatcher(
    private val computer: Computer,
    private val ports: SessionPorts,
    private val random: Random,
    private val now: () -> Long,
) {
    private val link = StateMachine(LinkState.Connecting(), LinkTransition)
    private val listed = MutableStateFlow(ListedSessions())

    /** The user's "now": it ends any pause. */
    private val nudge = Channel<Unit>(Channel.CONFLATED)

    /** The state now and after every change. */
    val state: Flow<SessionsState> = combine(link.state, listed) { link, listed -> snapshot(link, listed) }

    /** The state right now, for the first frame. */
    fun current(): SessionsState = snapshot(link.state.value, listed.value)

    private fun snapshot(link: LinkState, listed: ListedSessions) = SessionsState(computer, link, listed)

    /** Reads or connects at once instead of after the pause. */
    fun nudge() {
        nudge.trySend(Unit)
    }

    /** Pins the key the user just compared and connects. The key shown is the key pinned, never a later one. */
    suspend fun trustShownIdentity() {
        val cause = (link.state.value as? LinkState.NeedsUser)?.cause
        if (cause is ConnectError.UnverifiedIdentity && ports.computers.pin(computer.id, cause.offered).succeeded()) {
            nudge()
        }
    }

    /** Runs until it is cancelled; the connection is closed on every way out. */
    suspend fun watch() {
        while (true) {
            link.dispatch(LinkEvent.Dialled)
            val lost = when (val connected = connect()) {
                is Outcome.Failure -> connected.error
                is Outcome.Success -> readUntilLost(connected.value)
            }
            when (val next = link.dispatch(LinkEvent.Failed(lost))) {
                is LinkState.Retrying -> pause(HostTimings.retryPause(next.failures, random))
                is LinkState.NeedsUser, is LinkState.Connecting, LinkState.Online -> nudge.receive()
            }
        }
    }

    private suspend fun connect(): Outcome<HostTransport, ConnectError> =
        when (val pinned = ports.computers.pinnedKey(computer.id)) {
            // Without the stored identity nothing can be verified, so nothing is connected (US-006.6).
            is Outcome.Failure -> Outcome.Failure(ConnectError.Interrupted)

            is Outcome.Success -> ports.connector.connect(computer.address, pinned.value)
        }

    private suspend fun readUntilLost(transport: HostTransport): ConnectError = try {
        link.dispatch(LinkEvent.SignedIn)
        val source = ports.sources.over(transport)
        while (read(source)) {
            pause(if (listed.value.problem == null) HostTimings.refresh else HostTimings.refreshAfterProblem)
        }
        ConnectError.Interrupted
    } finally {
        transport.close()
    }

    /** Reads the list once; `false` when the connection is gone. An older list stays on screen after a failure. */
    private suspend fun read(source: SessionSource): Boolean {
        val answer = source.list()
        val problem = answer.errorOrNull()
        val gone = problem is SessionListError.Transport && problem.cause == HostError.NotConnected
        if (!gone) {
            listed.update { before ->
                answer.getOrNull()?.let { ListedSessions(sessionBoard(it), now()) } ?: before.copy(problem = problem)
            }
        }
        return !gone
    }

    private suspend fun pause(length: Duration) {
        withTimeoutOrNull(length) { nudge.receive() }
    }

    private fun <T> Outcome<T, *>.succeeded(): Boolean = this is Outcome.Success
}
