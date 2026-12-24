package com.vibeskoding.familiar.host.session

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.BackgroundOff
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.host.connection.HostLink
import kotlinx.coroutines.flow.Flow

/**
 * The sessions of one computer at one moment; [isComplete] is false while saved conversations are still missing. With
 * [backgroundOff] the command lists nothing that runs, and [rows] are the saved conversations alone.
 */
public data class SessionReading(
    val rows: List<SessionRow>,
    val isComplete: Boolean,
    val backgroundOff: BackgroundOff? = null,
)

/** Watches the sessions of one connected computer; the agent adapter implements it. It only reads. */
public fun interface SessionFeed {
    /**
     * Emits a reading after every change for as long as it is collected. [known] is an earlier complete reading; only
     * what changed since then is read again, and an empty list reads everything. It ends when the connection does.
     */
    public fun follow(link: HostLink, known: List<SessionRow>): Flow<Outcome<SessionReading, SessionListError>>
}
