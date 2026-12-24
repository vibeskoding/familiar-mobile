package com.vibeskoding.familiar.host.session

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.connection.HostLink

public fun interface ScratchReader {
    /** How many files the scratch folders of the jobs of [row] hold together. It only reads. */
    public suspend fun count(link: HostLink, row: SessionRow): Outcome<Int, ChangeError>
}

/** The scratch files that dismissing a session would erase, asked before the person decides. */
public fun interface ScratchFiles {
    public suspend fun count(session: SessionEntry): Outcome<Int, ChangeError>
}

/** [ScratchFiles] of the computer the session lies on. */
public fun liveScratchFiles(connections: HostConnections, reader: ScratchReader): ScratchFiles =
    ScratchFiles { session ->
        when (val link = connections.link(session.ref.computerId)) {
            is Outcome.Failure -> Outcome.Failure(ChangeError.Host(link.error))
            is Outcome.Success -> reader.count(link.value, session.row)
        }
    }
