package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.mapError
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.files.FileError
import com.vibeskoding.familiar.host.transcript.ConversationPage
import com.vibeskoding.familiar.host.transcript.ConversationReader
import com.vibeskoding.familiar.host.transcript.ConversationUpdate
import com.vibeskoding.familiar.host.transcript.PageCursor
import com.vibeskoding.familiar.host.transcript.TailMark
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.transformWhile
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private val FIRST_PAUSE = 250.milliseconds
private val LONGEST_PAUSE = 30.seconds

private typealias Update = Outcome<ConversationUpdate, HostError>

/**
 * Reads conversations from the transcript files of the computer's CLI over the file channel (pattern: ports and
 * adapters). It starts no process of the CLI and writes nothing on either side.
 */
public class CliConversationReader(private val connections: HostConnections) : ConversationReader {
    /**
     * After a failure the same position is followed again: as soon as the computer is back, and with longer and longer
     * pauses while something else is wrong.
     */
    override fun follow(session: SessionRef, from: TailMark?): Flow<Update> = flow {
        val tail = TranscriptTail(from)
        var pause = FIRST_PAUSE
        while (true) {
            val before = tail.mark
            val failure = followOnce(session, tail)
            failure?.let { emit(Outcome.Failure(it)) }
            pause = if (tail.mark == before) (pause * 2).coerceAtMost(LONGEST_PAUSE) else FIRST_PAUSE
            waitToTryAgain(session.computerId, failure, pause)
        }
    }

    override suspend fun earlier(session: SessionRef, cursor: PageCursor): Outcome<ConversationPage, HostError> =
        connections.link(session.computerId).flatMap { link ->
            TranscriptLines(link.files, cursor.path).conversationPage(cursor)
                .mapError { hostError(it, session.sessionId) }
        }

    /** Asking for the link again would connect a computer that the person disconnected, so its state is awaited. */
    private suspend fun waitToTryAgain(computerId: Long, failure: HostError?, pause: Duration) {
        delay(pause)
        if (failure == HostError.NotConnected) {
            connections.states().first { it[computerId] is ConnectionState.Online }
        }
    }

    /** Follows over one connection until that ends; returns why, or `null` when the watching just stopped. */
    private suspend fun FlowCollector<Update>.followOnce(session: SessionRef, tail: TranscriptTail): HostError? =
        when (val link = connections.link(session.computerId)) {
            is Outcome.Failure -> link.error
            is Outcome.Success -> followOver(link.value, session.sessionId, tail)
        }

    private suspend fun FlowCollector<Update>.followOver(
        link: HostLink,
        id: SessionId,
        tail: TranscriptTail,
    ): HostError? {
        var ended: HostError? = null
        tail.reconnected()
        val updates: Flow<Update> = link.follow(watchTranscriptScript(id))
            // While one sighting is read, only the newest of those that follow matters.
            .conflate()
            .transformWhile { line ->
                when (line) {
                    is Outcome.Failure -> ended = line.error
                    is Outcome.Success -> ended = look(link, id, tail, line.value)
                }
                ended == null
            }
        emitAll(updates)
        return ended
    }

    /** Reads what the sighting [line] adds. Returns a failure that ends the connection; any other one is emitted. */
    private suspend fun FlowCollector<Update>.look(
        link: HostLink,
        id: SessionId,
        tail: TranscriptTail,
        line: String,
    ): HostError? {
        val seen = transcriptSighting(line)
        val failure = if (seen == null) FileError.NotFound else tail.advance(link.files, seen, this)
        return when (failure) {
            // A file that changed was replaced since the sighting: the next one is on its way.
            null, FileError.Changed -> null

            is FileError.Host -> failure.cause

            FileError.NotFound, FileError.NotAllowed, FileError.NoSpace -> {
                emit(Outcome.Failure(hostError(failure, id)))
                null
            }
        }
    }

    private fun hostError(error: FileError, id: SessionId): HostError = when (error) {
        FileError.NotFound -> HostError.NotFound(id)
        FileError.NotAllowed -> HostError.Rejected("the transcript may not be read")
        FileError.Changed -> HostError.Failed("the transcript was replaced")
        FileError.NoSpace -> HostError.Failed("no space")
        is FileError.Host -> error.cause
    }
}
