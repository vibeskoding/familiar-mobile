package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.core.result.mapError
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.text.cleanName
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.session.SessionListError
import com.vibeskoding.familiar.host.session.SessionSource
import com.vibeskoding.familiar.host.session.SessionSourceFactory
import com.vibeskoding.familiar.host.transport.HostTransport
import com.vibeskoding.familiar.host.transport.ScriptOutput
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Longest wait for one list: a cold start of the CLI on a busy computer takes a few seconds. */
private val LIST_TIMEOUT: Duration = 20.seconds

/** How much of the command's own error text is shown (US-011.5). */
private const val MAX_ERROR_CHARS = 200

/** Lists sessions with `claude agents --json --all`, run by the user's own command on the computer. */
public class CliSessionSource(private val transport: HostTransport) : SessionSource {
    override suspend fun list(): Outcome<List<SessionRow>, SessionListError> =
        transport.run(LIST_SESSIONS_SCRIPT, LIST_TIMEOUT)
            .mapError { SessionListError.Transport(it) }
            .flatMap(::listedRows)

    public companion object {
        /** Makes a source for each connection. */
        public val factory: SessionSourceFactory = SessionSourceFactory { CliSessionSource(it) }
    }
}

/** The rows in the [output] of the list command, or why there are none. O(n) in the length of the output. */
internal fun listedRows(output: ScriptOutput): Outcome<List<SessionRow>, SessionListError> = when (output.exitCode) {
    0 -> parseAgents(output.stdout).map { it.map(::sessionRowOf) }.mapError { SessionListError.UnexpectedOutput }
    EXIT_COMMAND_NOT_FOUND -> Outcome.Failure(SessionListError.CommandNotFound)
    else -> Outcome.Failure(SessionListError.CommandFailed(output.exitCode, excerptOf(output)))
}

/** This error as one of the connection, for a caller that needed the list only to act on a session. */
internal fun SessionListError.asHostError(): HostError = when (this) {
    is SessionListError.Transport -> cause
    is SessionListError.CommandFailed -> HostError.Failed(message)
    SessionListError.CommandNotFound -> HostError.Failed("command not found")
    SessionListError.UnexpectedOutput -> HostError.Failed("the session list could not be read")
}

private fun excerptOf(output: ScriptOutput): String =
    cleanName(output.stderr.ifBlank { output.stdout }.take(MAX_ERROR_CHARS))
