package com.vibeskoding.familiar.host.session

import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.composer.PromptDesk
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.connection.HostLink
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Where the start of a new session is. */
public sealed interface NewSessionState {
    public data object Idle : NewSessionState

    /** The prompt is held until the computer is connected (US-030.4); only here it can be cancelled. */
    public data class Waiting(val request: StartRequest) : NewSessionState

    public data class Starting(val request: StartRequest) : NewSessionState

    public data class Failed(val request: StartRequest, val error: StartError) : NewSessionState

    /** [asksFirst] as in [StartedSession]. */
    public data class Started(val session: SessionRef, val asksFirst: Boolean = false) : NewSessionState
}

/**
 * What a start uses. [onStarted] reads the list again, so that the new session is on it at once; [prompts] is read only
 * when a prompt was too long for one command.
 */
public class NewSessionPorts(
    public val connections: HostConnections,
    public val starter: SessionStarter,
    public val onStarted: () -> Unit,
    public val prompts: () -> PromptDesk,
)

/**
 * Starts one new session at a time. A start belongs to [scope] and not to a screen, so it goes on when the person looks
 * at something else. It runs once: after an error only the person starts again, because a session may run already.
 */
public class NewSessions(private val ports: NewSessionPorts, private val scope: CoroutineScope) {
    private val current = MutableStateFlow<NewSessionState>(NewSessionState.Idle)
    private var running: Job? = null

    public val state: StateFlow<NewSessionState> = current.asStateFlow()

    /** A person's tap; ignored while another start is on its way. */
    public fun start(request: StartRequest) {
        val before = current.value
        val isBusy = before is NewSessionState.Waiting || before is NewSessionState.Starting
        val waiting = NewSessionState.Waiting(request)
        if (!isBusy && current.compareAndSet(before, waiting)) running = scope.launch { run(waiting) }
    }

    /** Takes back a start that still waits for the connection; one that reached the computer goes on. */
    public fun cancel() {
        val waiting = current.value as? NewSessionState.Waiting ?: return
        if (current.compareAndSet(waiting, NewSessionState.Idle)) running?.cancel()
    }

    /** The person has seen how the last start ended. */
    public fun finish() {
        val seen = current.value
        if (seen is NewSessionState.Failed || seen is NewSessionState.Started) {
            current.compareAndSet(seen, NewSessionState.Idle)
        }
    }

    /** Whoever changes the waiting state first decides: a cancelled start never reaches the computer. */
    private suspend fun run(waiting: NewSessionState.Waiting) {
        val request = waiting.request
        when (val link = linkTo(request.computerId)) {
            is Outcome.Failure ->
                current.compareAndSet(waiting, NewSessionState.Failed(request, StartError.Host(link.error)))

            is Outcome.Success -> if (current.compareAndSet(waiting, NewSessionState.Starting(request))) {
                current.value = startOn(link.value, request)
            }
        }
    }

    private suspend fun linkTo(computerId: Long): Outcome<HostLink, HostError> {
        val first = ports.connections.link(computerId)
        if (first is Outcome.Success) return first
        ports.connections.states().first { it[computerId] is ConnectionState.Online }
        return ports.connections.link(computerId)
    }

    private suspend fun startOn(link: HostLink, request: StartRequest): NewSessionState =
        when (val started = ports.starter.start(link, request)) {
            is Outcome.Failure -> NewSessionState.Failed(request, started.error)

            is Outcome.Success -> {
                val session = SessionRef(request.computerId, started.value.sessionId)
                if (started.value.rest.isNotEmpty()) ports.prompts().send(session, started.value.rest)
                ports.onStarted()
                NewSessionState.Started(session, started.value.asksFirst)
            }
        }
}
