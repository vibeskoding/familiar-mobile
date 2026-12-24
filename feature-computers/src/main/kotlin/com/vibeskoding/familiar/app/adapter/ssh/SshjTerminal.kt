package com.vibeskoding.familiar.app.adapter.ssh

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.terminal.TerminalChannel
import com.vibeskoding.familiar.host.terminal.TerminalSize
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import net.schmizz.sshj.connection.channel.direct.Session
import java.io.IOException

/** One pseudo-terminal over the exec channel [session] that runs [command]; [release] gives its place back. */
internal class SshjTerminal(
    private val session: Session,
    private val command: Session.Command,
    private val io: CoroutineDispatcher,
    private val release: suspend () -> Unit,
) : TerminalChannel {
    /** Keeps the order of two writes; a paste must never be cut by a key. */
    private val writing = Mutex()

    /** Ending the collection detaches, see [bytesOf]. */
    override val output: Flow<ByteArray> = bytesOf(session, command.inputStream, io)

    override suspend fun write(bytes: ByteArray): Outcome<Unit, HostError> = writing.withLock {
        attempt {
            command.outputStream.write(bytes)
            command.outputStream.flush()
        }
    }

    override suspend fun resize(size: TerminalSize): Outcome<Unit, HostError> = attempt {
        (session as Session.Shell).changeWindowDimensions(size.columns, size.rows, 0, 0)
    }

    override suspend fun close() {
        withContext(NonCancellable + io) { session.closeQuietly() }
        release()
    }

    @Suppress("SwallowedException") // reason: the terminal is gone; the caller opens another one and needs no detail
    private suspend fun attempt(work: () -> Unit): Outcome<Unit, HostError> = withContext(io) {
        try {
            if (session.isOpen) Outcome.Success(work()) else Outcome.Failure(HostError.NotConnected)
        } catch (_: IOException) {
            Outcome.Failure(HostError.NotConnected)
        }
    }
}
