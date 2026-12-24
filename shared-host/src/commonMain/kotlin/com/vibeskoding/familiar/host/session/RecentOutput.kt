package com.vibeskoding.familiar.host.session

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.connection.HostLink

/** Reads what a background session printed last; the agent adapter implements it. It only reads. */
public fun interface OutputReader {
    /** The last lines of the job of [row], with whatever control sequences the program wrote. */
    public suspend fun recent(link: HostLink, row: SessionRow): Outcome<String, ChangeError>
}

/** What a background session printed last, wherever it is asked for (US-097.3). */
public fun interface RecentOutput {
    public suspend fun of(session: SessionEntry): Outcome<String, ChangeError>
}

/** [RecentOutput] of the computer the session lies on. */
public fun liveRecentOutput(connections: HostConnections, reader: OutputReader): RecentOutput =
    RecentOutput { session ->
        when (val link = connections.link(session.ref.computerId)) {
            is Outcome.Failure -> Outcome.Failure(ChangeError.Host(link.error))
            is Outcome.Success -> reader.recent(link.value, session.row)
        }
    }
