package com.vibeskoding.familiar.app.adapter.ssh

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.fold
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.transport.HostTimings
import com.vibeskoding.familiar.host.transport.HostTransport
import com.vibeskoding.familiar.host.transport.REMOTE_SHELL
import com.vibeskoding.familiar.host.transport.ScriptOutput
import com.vibeskoding.familiar.host.transport.remoteScript
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import net.schmizz.sshj.SSHClient
import net.schmizz.sshj.connection.channel.direct.Session
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlin.time.Duration

/**
 * Technical safeguard on untrusted host output: a script that never stops printing cannot fill the phone's memory. It
 * is four times what the largest parser accepts.
 */
private const val MAX_OUTPUT_BYTES = 4 * 1024 * 1024

/** The exit code of a shell whose job was ended with SIGTERM, which is what the time limit on the computer does. */
private const val EXIT_TERMINATED = 143

/** Runs scripts over one authenticated sshj connection, one exec channel each. It owns [client]. */
internal class SshjTransport(private val client: SSHClient, private val io: CoroutineDispatcher) : HostTransport {
    private val nextRun = AtomicLong(1)

    override suspend fun run(script: String, timeout: Duration): Outcome<ScriptOutput, HostError> =
        remoteScript(script, nextRun.getAndIncrement(), timeout).fold(
            onSuccess = { wrapped ->
                withTimeoutOrNull(timeout + HostTimings.scriptGrace) { runWrapped(wrapped) }
                    ?: Outcome.Failure(HostError.TimedOut)
            },
            onFailure = { Outcome.Failure(HostError.Rejected("script holds NUL")) },
        )

    override suspend fun close() = withContext(NonCancellable + io) { client.closeQuietly() }

    private suspend fun runWrapped(wrapped: String): Outcome<ScriptOutput, HostError> {
        val channel = withContext(io) { openChannel() } ?: return Outcome.Failure(HostError.NotConnected)
        return try {
            abortable(io, abort = channel::closeQuietly) { exchange(channel, wrapped) }
        } finally {
            withContext(NonCancellable + io) { channel.closeQuietly() }
        }
    }

    /** A new channel, or `null` when the connection is gone; the library throws for a closed client, so ask first. */
    @Suppress("SwallowedException") // reason: any failure to open a channel means the connection is gone
    private fun openChannel(): Session? = try {
        if (client.isConnected && client.isAuthenticated) client.startSession() else null
    } catch (_: IOException) {
        null
    } catch (_: IllegalStateException) {
        // The connection ended between the check and the call.
        null
    }

    /** Input stays open while the script runs: its end is what tells the computer that the phone is gone. */
    @Suppress("SwallowedException") // reason: the link broke; the caller reconnects and needs no detail
    private suspend fun CoroutineScope.exchange(channel: Session, wrapped: String): Outcome<ScriptOutput, HostError> =
        try {
            val command = channel.exec(REMOTE_SHELL)
            command.outputStream.write(wrapped.encodeToByteArray())
            command.outputStream.flush()
            val errors = async { readOrStop(channel, command.errorStream) }
            val output = readOrStop(channel, command.inputStream)
            finish(command, output, errors.await())
        } catch (_: IOException) {
            Outcome.Failure(HostError.NotConnected)
        }

    /**
     * Reads one stream of the script. The script may print to both, and one that never stops keeps the other stream
     * open for ever, so whichever reader reaches the limit first closes the channel. That ends the script and both
     * reads.
     */
    private fun readOrStop(channel: Session, stream: InputStream): StreamEnd =
        stream.readToEnd().also { if (it == StreamEnd.TooLong) channel.closeQuietly() }

    private fun finish(
        command: Session.Command,
        output: StreamEnd,
        errors: StreamEnd,
    ): Outcome<ScriptOutput, HostError> = when {
        output == StreamEnd.TooLong || errors == StreamEnd.TooLong ->
            Outcome.Failure(HostError.Rejected("output is longer than $MAX_OUTPUT_BYTES bytes"))

        output is StreamEnd.Text && errors is StreamEnd.Text -> {
            command.join(HostTimings.scriptGrace.inWholeSeconds, TimeUnit.SECONDS)
            resultOf(command.exitStatus, output.text, errors.text)
        }

        else -> Outcome.Failure(HostError.NotConnected)
    }

    private fun resultOf(status: Int?, output: String, errors: String): Outcome<ScriptOutput, HostError> =
        when (status) {
            null -> Outcome.Failure(HostError.NotConnected)
            EXIT_TERMINATED -> Outcome.Failure(HostError.TimedOut)
            else -> Outcome.Success(ScriptOutput(status, output, errors))
        }
}

/** How reading a stream ended. A value, because an exception of one reader would end the coroutine of the other. */
private sealed interface StreamEnd {
    data class Text(val text: String) : StreamEnd

    /** It passed [MAX_OUTPUT_BYTES] and was not read further. */
    data object TooLong : StreamEnd

    /** The connection broke. */
    data object Broken : StreamEnd
}

/** Reads the stream to its end as UTF-8. O(n) time and space, n up to [MAX_OUTPUT_BYTES]. */
@Suppress("SwallowedException") // reason: the only cause is a broken link, which [StreamEnd.Broken] says
private fun InputStream.readToEnd(): StreamEnd = try {
    val collected = ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var count = read(buffer)
    while (count >= 0 && collected.size() <= MAX_OUTPUT_BYTES) {
        collected.write(buffer, 0, count)
        count = read(buffer)
    }
    if (collected.size() > MAX_OUTPUT_BYTES) StreamEnd.TooLong else StreamEnd.Text(collected.toString(Charsets.UTF_8))
} catch (_: IOException) {
    StreamEnd.Broken
}

@Suppress("SwallowedException") // reason: a channel that cannot be closed politely ends with its connection
private fun Session.closeQuietly() {
    try {
        close()
    } catch (_: IOException) {
        return
    }
}
