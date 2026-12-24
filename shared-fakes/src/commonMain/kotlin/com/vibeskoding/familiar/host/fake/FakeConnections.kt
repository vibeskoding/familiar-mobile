package com.vibeskoding.familiar.host.fake

import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.FollowUse
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.files.RemoteFiles
import com.vibeskoding.familiar.host.terminal.TerminalChannel
import com.vibeskoding.familiar.host.terminal.TerminalSize
import com.vibeskoding.familiar.host.transport.ScriptOutput
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asFlow
import kotlin.time.Duration

/** Connections a test sets by hand: put a [HostLink] in [links] and a state in [states]. */
public class FakeConnections(public val links: MutableMap<Long, HostLink> = mutableMapOf()) : HostConnections {
    /** What [states] emits. */
    public val current: MutableStateFlow<Map<Long, ConnectionState>> = MutableStateFlow(emptyMap())

    override fun states(): Flow<Map<Long, ConnectionState>> = current

    override suspend fun link(computerId: Long): Outcome<HostLink, HostError> =
        links[computerId]?.let { Outcome.Success(it) } ?: Outcome.Failure(HostError.NotConnected)

    override suspend fun retry(computerId: Long): Unit = Unit

    override suspend fun disconnect(computerId: Long) {
        links.remove(computerId)
    }
}

/** A connection with scripted answers: [answers] by script text, [lines] for every followed script. */
public class FakeLink(
    override val files: RemoteFiles = FakeRemoteFiles(),
    public val answers: Map<String, ScriptOutput> = emptyMap(),
    public val lines: List<String> = emptyList(),
) : HostLink {
    /** Every script that was run, in order. */
    public val ran: MutableList<String> = mutableListOf()

    override suspend fun run(script: String, timeout: Duration): Outcome<ScriptOutput, HostError> {
        ran += script
        return answers[script]?.let { Outcome.Success(it) } ?: Outcome.Failure(HostError.Failed("no scripted answer"))
    }

    override fun follow(script: String, use: FollowUse): Flow<Outcome<String, HostError>> =
        lines.map { Outcome.Success(it) }.asFlow()

    override suspend fun openTerminal(command: String, size: TerminalSize): Outcome<TerminalChannel, HostError> =
        Outcome.Failure(HostError.NotConnected)

    override suspend fun close(): Unit = Unit
}
