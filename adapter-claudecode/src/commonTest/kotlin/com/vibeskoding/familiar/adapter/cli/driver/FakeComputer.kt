package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.FollowUse
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.files.RemoteFiles
import com.vibeskoding.familiar.host.session.SessionDirectory
import com.vibeskoding.familiar.host.session.WakeError
import com.vibeskoding.familiar.host.terminal.TerminalChannel
import com.vibeskoding.familiar.host.terminal.TerminalSize
import com.vibeskoding.familiar.host.transport.ScriptOutput
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlin.time.Duration

/** A list with one session, whose row is what [row] gives; null is a session nobody knows. */
internal class OneSession(private val row: () -> SessionRow?) : SessionDirectory {
    override fun sessions(): Flow<List<SessionEntry>> = emptyFlow()

    override fun session(ref: SessionRef): Flow<SessionEntry?> = flowOf(row()?.let { SessionEntry(ref, "pc", it) })

    override suspend fun refresh() = Unit

    override suspend fun wake(session: SessionRef): Outcome<SessionRef, WakeError> = error("the driver wakes nothing")
}

/** The connections to one computer; [link] is null while there is none. */
internal class OneComputer(var link: HostLink?) : HostConnections {
    override fun states() = error("not used")

    override suspend fun link(computerId: Long): Outcome<HostLink, HostError> =
        link?.let { Outcome.Success(it) } ?: Outcome.Failure(HostError.NotConnected)

    override suspend fun retry(computerId: Long) = Unit

    override suspend fun disconnect(computerId: Long) = Unit
}

/** A link whose scripts print what [answer] gives, null for a broken link, and whose terminals come from [open]. */
internal class ScriptedLink(
    private val answer: (String) -> String?,
    /** Runs while a script is on its way; a test lets other things happen here. */
    private val meanwhile: suspend (String) -> Unit = {},
    private val open: (String, TerminalSize) -> TerminalChannel,
) : HostLink {
    override val files: RemoteFiles get() = error("not used")

    override suspend fun run(script: String, timeout: Duration): Outcome<ScriptOutput, HostError> {
        meanwhile(script)
        return answer(script)?.let { Outcome.Success(ScriptOutput(0, it, "")) }
            ?: Outcome.Failure(HostError.NotConnected)
    }

    override fun follow(script: String, use: FollowUse): Flow<Outcome<String, HostError>> = emptyFlow()

    override suspend fun openTerminal(command: String, size: TerminalSize): Outcome<TerminalChannel, HostError> =
        Outcome.Success(open(command, size))

    override suspend fun close() = Unit
}
