package com.vibeskoding.familiar.host.transport

import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.agent.HostError
import kotlin.time.Duration

/** What a finished remote script left: its exit [exitCode] and its output, decoded as UTF-8. All of it is untrusted. */
public data class ScriptOutput(val exitCode: Int, val stdout: String, val stderr: String)

/**
 * A live, authenticated connection to one computer (pattern: ports and adapters). It only runs short scripts; closing
 * it ends the connection and everything the scripts still run on the computer.
 */
public interface HostTransport {
    /**
     * Runs [script] with the POSIX shell of the computer and waits for its end. The script gets no input. After
     * [timeout] it is ended on the computer and the result is [HostError.TimedOut]. Cancelling the call ends it too.
     */
    public suspend fun run(script: String, timeout: Duration): Outcome<ScriptOutput, HostError>

    /** Ends the connection; safe to call twice. */
    public suspend fun close()
}

/** Opens connections. */
public fun interface HostConnector {
    /**
     * Connects to [address] and signs in with this phone's key. [pinned] is the only host key that is accepted: with
     * `null` nothing is, and the result is [ConnectError.UnverifiedIdentity] with the key that was offered. No sign-in
     * is ever attempted before the host key matched. The caller closes the transport.
     */
    public suspend fun connect(address: SshAddress, pinned: HostKey?): Outcome<HostTransport, ConnectError>
}
