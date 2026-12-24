package com.vibeskoding.familiar.host.connection

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.files.RemoteFiles
import com.vibeskoding.familiar.host.terminal.TerminalChannel
import com.vibeskoding.familiar.host.terminal.TerminalSize
import com.vibeskoding.familiar.host.transport.HostTransport
import kotlinx.coroutines.flow.Flow

/** What a followed script feeds. It decides which one gives way when the connection has no free channel left. */
public enum class FollowUse {
    /** The feed of approval events; it is never interrupted. */
    Events,

    /** Anything that can start again from an offset, such as a transcript. */
    Content,
}

/**
 * Everything one live connection offers, within the channel budget of the plan (at most 8 channels). The connection
 * manager owns it: a feature uses it and never closes it.
 */
public interface HostLink : HostTransport {
    /** The computer's files over the one SFTP channel. */
    public val files: RemoteFiles

    /**
     * Runs [script] for as long as the flow is collected and emits its standard output line by line. Cancelling the
     * collection ends the script on the computer. A line is untrusted.
     *
     * The flow ends with one failure when the script did not finish by itself: [HostError.NotConnected] when the link
     * broke, [HostError.Rejected] when a newer channel took the place of this one ([FollowUse.Content] only). Follow
     * again from the last offset then. It completes without a failure when the script ended with 0.
     */
    public fun follow(script: String, use: FollowUse = FollowUse.Content): Flow<Outcome<String, HostError>>

    /** Runs [command] in a new pseudo-terminal; the caller closes the channel. */
    public suspend fun openTerminal(command: String, size: TerminalSize): Outcome<TerminalChannel, HostError>
}
