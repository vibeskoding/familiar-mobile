package com.vibeskoding.familiar.host.connection

import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.connection.ConnectionState

/** What the person reads while the app keeps connections in the background (US-057.1); computers by their label. */
public data class BackgroundNotice(
    public val connected: List<String>,
    /** Kept, but not reached at this moment. */
    public val connecting: List<String>,
    public val sessions: ActiveSessions,
)

/** The notice for [kept], or null when nothing is kept in the background. O(computers). */
public fun noticeOf(
    kept: KeptConnections,
    states: Map<Long, ConnectionState>,
    computers: List<Computer>,
): BackgroundNotice? {
    val active = (kept as? KeptConnections.Only)?.computers.orEmpty()
    if (active.isEmpty()) return null
    val (connected, connecting) = computers.filter { it.id in active }
        .partition { states[it.id] is ConnectionState.Online }
    return BackgroundNotice(
        connected = connected.map { it.label },
        connecting = connecting.map { it.label },
        sessions = ActiveSessions(
            working = active.values.sumOf { it.working },
            waiting = active.values.sumOf { it.waiting },
        ),
    )
}
