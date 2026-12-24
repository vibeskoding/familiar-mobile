package com.vibeskoding.familiar.host.session

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.connection.HostConnections
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Lets a person rename, move, stop, restart or dismiss a session, wherever it is shown. */
public interface SessionControl {
    /** The changes on their way. */
    public val running: StateFlow<Map<SessionRef, SessionChange>>

    /** Does [change] and returns when the computer's list shows it. After an error nothing is tried again by itself. */
    public suspend fun change(session: SessionEntry, change: SessionChange): Outcome<Unit, ChangeError>
}

/** What a [LiveSessionControl] works with; [onChanged] reads the list again. */
public class ControlPorts(
    public val connections: HostConnections,
    public val changer: SessionChanger,
    public val onChanged: () -> Unit,
)

/** One change at a time for each session. A change belongs to [scope], so it goes on when its screen is left. */
public class LiveSessionControl(private val ports: ControlPorts, private val scope: CoroutineScope) : SessionControl {
    private val current = MutableStateFlow<Map<SessionRef, SessionChange>>(emptyMap())

    override val running: StateFlow<Map<SessionRef, SessionChange>> = current.asStateFlow()

    override suspend fun change(session: SessionEntry, change: SessionChange): Outcome<Unit, ChangeError> =
        if (claim(session.ref, change)) {
            scope.async { run(session, change) }.await()
        } else {
            Outcome.Failure(ChangeError.InProgress)
        }

    private fun claim(session: SessionRef, change: SessionChange): Boolean {
        while (true) {
            val now = current.value
            if (session in now) return false
            if (current.compareAndSet(now, now + (session to change))) return true
        }
    }

    private suspend fun run(session: SessionEntry, change: SessionChange): Outcome<Unit, ChangeError> = try {
        when (val link = ports.connections.link(session.ref.computerId)) {
            is Outcome.Failure -> Outcome.Failure(ChangeError.Host(link.error))
            is Outcome.Success -> ports.changer.change(link.value, session.row, change).also { ports.onChanged() }
        }
    } finally {
        current.update { it - session.ref }
    }
}
