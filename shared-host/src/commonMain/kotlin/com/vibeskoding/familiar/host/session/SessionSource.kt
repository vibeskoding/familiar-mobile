package com.vibeskoding.familiar.host.session

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.transport.HostTransport

/** Why the sessions of a computer could not be listed. */
public sealed interface SessionListError {
    /** The agent's command is not installed where a command line or a login shell of this user finds it. */
    public data object CommandNotFound : SessionListError

    /** The command ended with an error; [message] is the start of what it wrote, with invisible characters removed. */
    public data class CommandFailed(val exitCode: Int, val message: String) : SessionListError

    /** The command succeeded, but its output is not a list of sessions. */
    public data object UnexpectedOutput : SessionListError

    /** The script could not run: the connection is gone or the time was up. */
    public data class Transport(val cause: HostError) : SessionListError
}

/** Lists the sessions of one connected computer. It only reads. */
public fun interface SessionSource {
    /** Every session the agent knows, in the order it prints them. */
    public suspend fun list(): Outcome<List<SessionRow>, SessionListError>
}

/** Makes the [SessionSource] of a connection; the agent adapter implements it. */
public fun interface SessionSourceFactory {
    public fun over(transport: HostTransport): SessionSource
}
