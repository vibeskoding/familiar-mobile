package com.vibeskoding.familiar.app.adapter.ssh

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.ChannelBudget
import com.vibeskoding.familiar.host.connection.ChannelLease
import com.vibeskoding.familiar.host.connection.ChannelUse
import com.vibeskoding.familiar.host.connection.FollowUse
import com.vibeskoding.familiar.host.connection.OwnedLink
import com.vibeskoding.familiar.host.files.RemoteFiles
import com.vibeskoding.familiar.host.terminal.TerminalChannel
import com.vibeskoding.familiar.host.terminal.TerminalSize
import com.vibeskoding.familiar.host.transport.HostTimings
import com.vibeskoding.familiar.host.transport.REMOTE_SHELL
import com.vibeskoding.familiar.host.transport.ScriptOutput
import com.vibeskoding.familiar.host.transport.remoteScript
import com.vibeskoding.familiar.host.transport.terminalCommand
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.schmizz.sshj.SSHClient
import net.schmizz.sshj.connection.channel.direct.Session
import net.schmizz.sshj.transport.DisconnectListener
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import kotlin.time.Duration

private const val KEEP_ALIVE_REQUEST = "keepalive@openssh.com"
private const val TERMINAL_TYPE = "xterm-256color"

/**
 * Everything one authenticated sshj connection offers (adapter behind [OwnedLink]). It owns [client]; every channel
 * takes a place in one [ChannelBudget] and gives it back on every way out.
 */
internal class SshjLink(private val client: SSHClient, private val io: CoroutineDispatcher) : OwnedLink {
    private val budget = ChannelBudget()
    private val scripts = SshjTransport(client, io)
    private val remoteFiles = SshjFiles(client, budget, io)
    private val ended = CompletableDeferred<Unit>()

    override val files: RemoteFiles get() = remoteFiles

    init {
        client.transport.disconnectListener = DisconnectListener { _, _ -> ended.complete(Unit) }
        // The connection may have ended before the listener was there.
        if (!client.isConnected) ended.complete(Unit)
    }

    override suspend fun awaitEnd() = ended.await()

    override suspend fun close() {
        scripts.close()
        ended.complete(Unit)
    }

    /** A server that refuses the request has answered too; only silence and a broken link count as no answer. */
    override suspend fun answers(within: Duration): Boolean = withContext(io) {
        try {
            client.connection.sendGlobalRequest(KEEP_ALIVE_REQUEST, true, ByteArray(0))
                .retrieve(within.inWholeMilliseconds, TimeUnit.MILLISECONDS)
            true
        } catch (failure: IOException) {
            client.isConnected && generateSequence<Throwable>(failure) { it.cause }.none { it is TimeoutException }
        }
    }

    /** The time a script waits for its turn does not count for [timeout]. */
    override suspend fun run(script: String, timeout: Duration): Outcome<ScriptOutput, HostError> =
        budget.use(ChannelUse.Script) { scripts.run(script, timeout) }

    override fun follow(script: String, use: FollowUse): Flow<Outcome<String, HostError>> = flow {
        val wrapped = remoteScript(script, scripts.nextRunId(), HostTimings.longestFollow).getOrNull()
        if (wrapped == null) {
            emit(Outcome.Failure(HostError.Rejected("script holds NUL")))
            return@flow
        }
        val place = when (use) {
            FollowUse.Events -> ChannelUse.Events
            FollowUse.Content -> ChannelUse.Tail
        }
        budget.use(place) { lease -> followIn(lease, wrapped) }
    }

    private suspend fun FlowCollector<Outcome<String, HostError>>.followIn(lease: ChannelLease, wrapped: String) {
        val channel = client.openSession(io)
        if (channel == null) {
            emit(Outcome.Failure(HostError.NotConnected))
            return
        }
        try {
            val command = start { channel.exec(REMOTE_SHELL).also { it.send(wrapped) } }
            if (command == null) emit(Outcome.Failure(HostError.NotConnected)) else relay(lease, channel, command)
        } finally {
            withContext(NonCancellable + io) { channel.closeQuietly() }
        }
    }

    /** Passes the lines on and says at the end why there are no more, unless the script just finished. */
    private suspend fun FlowCollector<Outcome<String, HostError>>.relay(
        lease: ChannelLease,
        channel: Session,
        command: Session.Command,
    ) = coroutineScope {
        val watchers = listOf(launchEviction(lease, channel), launchDrain(channel, command))
        val lines = LineSplitter()
        bytesOf(channel, command.inputStream, io)
            .takeWhile { !lines.overflowed }
            .collect { bytes -> lines.add(bytes).forEach { emit(Outcome.Success(it)) } }
        val status = if (lines.overflowed) null else withContext(io) { exitOf(command) }
        val failure = when {
            lines.overflowed -> HostError.Rejected("a line is too long")
            lease.evicted.isCompleted -> HostError.Rejected(CHANNEL_LIMIT_REACHED)
            status == null -> HostError.NotConnected
            status == EXIT_TERMINATED -> HostError.TimedOut
            status != 0 -> HostError.Failed("the script ended with $status")
            else -> null
        }
        if (failure == null) lines.rest()?.let { emit(Outcome.Success(it)) } else emit(Outcome.Failure(failure))
        watchers.forEach { it.cancel() }
    }

    private fun CoroutineScope.launchEviction(lease: ChannelLease, channel: Session) = launch {
        lease.evicted.await()
        withContext(io) { channel.closeQuietly() }
    }

    /** An error output nobody reads would fill the shared window and stop the lines. */
    private fun CoroutineScope.launchDrain(channel: Session, command: Session.Command) = launch {
        bytesOf(channel, command.errorStream, io).collect { }
    }

    override suspend fun openTerminal(command: String, size: TerminalSize): Outcome<TerminalChannel, HostError> {
        val wrapped = terminalCommand(command).getOrNull()
            ?: return Outcome.Failure(HostError.Rejected("script holds NUL"))
        val lease = budget.acquire(ChannelUse.Terminal)
        var channel: Session? = null
        var opened: SshjTerminal? = null
        try {
            channel = client.openSession(io)
            val running = channel?.let { session ->
                start {
                    session.allocatePTY(TERMINAL_TYPE, size.columns, size.rows, 0, 0, emptyMap())
                    session.exec(wrapped)
                }
            }
            opened = running?.let { SshjTerminal(channel, it, io) { budget.release(lease) } }
            return opened?.let { Outcome.Success(it) } ?: Outcome.Failure(HostError.NotConnected)
        } finally {
            if (opened == null) {
                withContext(NonCancellable + io) { channel?.closeQuietly() }
                budget.release(lease)
            }
        }
    }

    /** Runs a step that starts a command; `null` when the link broke. */
    @Suppress("SwallowedException") // reason: the caller reconnects and needs no detail
    private suspend fun start(step: () -> Session.Command): Session.Command? = withContext(io) {
        try {
            step()
        } catch (_: IOException) {
            null
        }
    }

    internal companion object {
        /** Why a followed file ended early; the reader starts again from its offset when it is on screen. */
        const val CHANNEL_LIMIT_REACHED = "channel limit reached"
    }
}

@Suppress("SwallowedException") // reason: no exit status means a broken link, which is what `null` says
private fun exitOf(command: Session.Command): Int? = try {
    command.awaitExit()
} catch (_: IOException) {
    null
}

private fun Session.Command.send(text: String) {
    outputStream.write(text.encodeToByteArray())
    outputStream.flush()
}
