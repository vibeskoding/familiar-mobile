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
import com.vibeskoding.familiar.host.transcript.ConversationPage
import com.vibeskoding.familiar.host.transcript.ConversationReader
import com.vibeskoding.familiar.host.transcript.PageCursor
import kotlin.time.Duration.Companion.seconds

private val FIND_TIMEOUT = 10.seconds

/**
 * Prints the path of the transcript of [id], or nothing. A conversation that moved to another folder may have left a
 * file behind, so the one written last wins. The id has only letters, digits, `-` and `_` ([SessionId]).
 */
internal fun findTranscriptScript(id: SessionId): String =
    "ls -td -- \"\${CLAUDE_CONFIG_DIR:-\$HOME/.claude}\"/projects/*/'${id.value}.jsonl' 2>/dev/null | head -n 1"

/**
 * Reads conversations from the transcript files of the computer's CLI over the file channel (pattern: ports and
 * adapters). It starts no process of the CLI and writes nothing on either side.
 */
public class CliConversationReader(private val connections: HostConnections) : ConversationReader {
    override suspend fun latest(session: SessionRef): Outcome<ConversationPage, HostError> =
        connections.link(session.computerId).flatMap { link ->
            pathOf(link, session.sessionId).flatMap { path ->
                TranscriptLines(link.files, path).end()
                    .mapError { hostError(it, session.sessionId) }
                    .flatMap { end -> page(link, session.sessionId, PageCursor(path, end)) }
            }
        }

    override suspend fun earlier(session: SessionRef, cursor: PageCursor): Outcome<ConversationPage, HostError> =
        connections.link(session.computerId).flatMap { page(it, session.sessionId, cursor) }

    private suspend fun pathOf(link: HostLink, id: SessionId): Outcome<String, HostError> =
        link.run(findTranscriptScript(id), FIND_TIMEOUT).flatMap { output ->
            val path = output.stdout.removeSuffix("\n")
            if (path.startsWith('/')) Outcome.Success(path) else Outcome.Failure(HostError.NotFound(id))
        }

    private suspend fun page(link: HostLink, id: SessionId, cursor: PageCursor): Outcome<ConversationPage, HostError> =
        TranscriptLines(link.files, cursor.path).pageBefore(cursor.end)
            .mapError { hostError(it, id) }
            .map { page ->
                val view = conversationView(page.lines)
                val earlier = if (page.start > 0L) cursor.copy(end = page.start) else null
                ConversationPage(view.entries, view.results, earlier)
            }

    private fun hostError(error: FileError, id: SessionId): HostError = when (error) {
        FileError.NotFound -> HostError.NotFound(id)
        FileError.NotAllowed -> HostError.Rejected("the transcript may not be read")
        FileError.Changed -> HostError.Failed("the transcript was replaced")
        FileError.NoSpace -> HostError.Failed("no space")
        is FileError.Host -> error.cause
    }
}
