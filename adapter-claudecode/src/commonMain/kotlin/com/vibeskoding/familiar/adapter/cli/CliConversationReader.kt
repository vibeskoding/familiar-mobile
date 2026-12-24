package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.core.result.mapError
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.files.FileError
import com.vibeskoding.familiar.host.transcript.ConversationLines
import com.vibeskoding.familiar.host.transcript.ConversationPage
import com.vibeskoding.familiar.host.transcript.ConversationReader
import com.vibeskoding.familiar.host.transcript.ConversationUpdate
import com.vibeskoding.familiar.host.transcript.PageCursor
import com.vibeskoding.familiar.host.transcript.TailMark
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.transformWhile

private typealias Update = Outcome<ConversationUpdate, HostError>

/**
 * Reads conversations from the transcript files of the computer's CLI over the file channel (pattern: ports and
 * adapters). It starts no process of the CLI and writes nothing on either side. [source] says which file of a session
 * is read.
 */
public class CliConversationReader internal constructor(
    private val connections: HostConnections,
    private val source: TranscriptSource,
) : ConversationReader {
    /** Reads the conversations of the sessions themselves. */
    public constructor(connections: HostConnections) : this(connections, MainTranscript)

    /** After a failure the same position is followed again. */
    override fun follow(session: SessionRef, from: TailMark?): Flow<Update> = flow {
        val tail = TranscriptTail(from, source::view)
        connections.followAgain(session.computerId, onFailure = { emit(Outcome.Failure(it)) }) { link ->
            val before = tail.mark
            val failure = followOver(link, session.sessionId, tail)
            FollowEnd(failure, brought = tail.mark != before)
        }
    }

    override suspend fun earlier(session: SessionRef, cursor: PageCursor): Outcome<ConversationPage, HostError> =
        connections.link(session.computerId).flatMap { link ->
            TranscriptLines(link.files, cursor.path).conversationPage(cursor, source::view)
                .mapError { hostError(it, session.sessionId) }
        }

    override suspend fun beginning(session: SessionRef, cursor: PageCursor): Outcome<ConversationLines, HostError> =
        connections.link(session.computerId).flatMap { link ->
            TranscriptLines(link.files, cursor.path).linesFrom(0L, cursor.end).map { source.view(it.lines) }
                .mapError { hostError(it, session.sessionId) }
        }

    /** Follows over one connection until that ends; returns why, or `null` when the watching just stopped. */
    private suspend fun FlowCollector<Update>.followOver(
        link: HostLink,
        id: SessionId,
        tail: TranscriptTail,
    ): HostError? {
        var ended: HostError? = null
        tail.reconnected()
        val updates: Flow<Update> = link.follow(watchFileScript(source.pathOf(id)))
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
