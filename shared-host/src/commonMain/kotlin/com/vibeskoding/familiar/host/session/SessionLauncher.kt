package com.vibeskoding.familiar.host.session

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.host.connection.HostLink

/** Continues a conversation in the background; the agent adapter implements it. */
public fun interface SessionLauncher {
    /**
     * Resumes the session of [row] without a prompt, unless a background process runs it already. The caller makes sure
     * that only one call for a session runs at a time.
     */
    public suspend fun resume(link: HostLink, row: SessionRow): Outcome<Unit, WakeError>
}
