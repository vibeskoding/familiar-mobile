package com.vibeskoding.familiar.app.adapter.ssh

import com.vibeskoding.familiar.host.transport.HostTimings
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.withContext
import net.schmizz.sshj.SSHClient
import net.schmizz.sshj.connection.channel.direct.Session
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.TimeUnit

/** A new channel. The library throws an unchecked exception for a closed client; here it is an [IOException] too. */
internal fun SSHClient.newSession(): Session = try {
    startSession()
} catch (closed: IllegalStateException) {
    throw IOException("the connection is closed", closed)
}

/**
 * A new channel, or `null` when the connection is gone. Opening is never cancelled half-way: the channel would exist
 * without an owner to close it. It is bounded by [HostTimings.answer], and the caller notices its cancellation right
 * after.
 */
@Suppress("SwallowedException") // reason: any failure to open a channel means the connection is gone
internal suspend fun SSHClient.openSession(io: CoroutineDispatcher): Session? = withContext(NonCancellable + io) {
    try {
        newSession()
    } catch (_: IOException) {
        null
    }
}

/**
 * The bytes of [stream] as they arrive, until the stream ends or the link breaks. Nothing is read ahead: a slow reader
 * slows the computer down through the SSH window. Cancelling the collection closes [channel], because a blocked read
 * notices nothing else.
 */
internal fun bytesOf(channel: Session, stream: InputStream, io: CoroutineDispatcher): Flow<ByteArray> = channelFlow {
    abortable(io, abort = channel::closeQuietly) {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var count = stream.readOrEnd(buffer)
        while (count >= 0) {
            if (count > 0) send(buffer.copyOf(count))
            count = stream.readOrEnd(buffer)
        }
    }
}.buffer(Channel.RENDEZVOUS)

@Suppress("SwallowedException") // reason: a broken link ends the stream; the exit status tells the two apart
private fun InputStream.readOrEnd(buffer: ByteArray): Int = try {
    read(buffer)
} catch (_: IOException) {
    -1
}

/** Waits for the end of the command; `null` when the link broke before it. Its output has ended already. */
internal fun Session.Command.awaitExit(): Int? {
    join(HostTimings.scriptGrace.inWholeSeconds, TimeUnit.SECONDS)
    return exitStatus
}

@Suppress("SwallowedException") // reason: a channel that cannot be closed politely ends with its connection
internal fun Session.closeQuietly() {
    try {
        close()
    } catch (_: IOException) {
        return
    }
}
