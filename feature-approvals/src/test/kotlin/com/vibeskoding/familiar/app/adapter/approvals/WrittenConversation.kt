package com.vibeskoding.familiar.app.adapter.approvals

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.transcript.ConversationEntry
import com.vibeskoding.familiar.core.transcript.ToolField
import com.vibeskoding.familiar.core.transcript.ToolResult
import com.vibeskoding.familiar.core.transcript.ToolStep
import com.vibeskoding.familiar.core.transcript.TranscriptItem
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.transcript.ConversationLines
import com.vibeskoding.familiar.host.transcript.ConversationPage
import com.vibeskoding.familiar.host.transcript.ConversationReader
import com.vibeskoding.familiar.host.transcript.ConversationUpdate
import com.vibeskoding.familiar.host.transcript.PageCursor
import com.vibeskoding.familiar.host.transcript.TailMark
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** The transcript of the main agent as far as its tool calls go; a call without a result is open. */
internal class WrittenConversation : ConversationReader {
    private val lines = MutableStateFlow(ConversationLines(emptyList(), emptyMap()))

    /** The agent calls Bash with [command]. */
    fun calls(id: String, command: String) = lines.update {
        val step = ToolStep(id, "Bash", listOf(ToolField("command", command)))
        val line = it.entries.size
        val said = ConversationEntry.Said(line.toLong(), TranscriptItem.ToolCall(line), steps = listOf(step))
        it.copy(entries = it.entries + said)
    }

    /** A line that is too large to be read: nobody can say which calls are in it. */
    fun hidesALine() = lines.update {
        it.copy(entries = it.entries + ConversationEntry.Large(it.entries.size.toLong(), bytes = 9_000_000L))
    }

    /** The call [id] ended. */
    fun ends(id: String) = lines.update { it.copy(results = it.results + (id to ToolResult("done"))) }

    override fun follow(session: SessionRef, from: TailMark?): Flow<Outcome<ConversationUpdate, HostError>> =
        lines.map {
            val mark = TailMark("path", "file", end = 0L, head = "")
            Outcome.Success(ConversationUpdate.Opened(ConversationPage(it, earlier = null), continues = true, mark))
        }

    override suspend fun earlier(session: SessionRef, cursor: PageCursor): Outcome<ConversationPage, HostError> =
        Outcome.Failure(HostError.NotConnected)

    override suspend fun beginning(session: SessionRef, cursor: PageCursor): Outcome<ConversationLines, HostError> =
        Outcome.Failure(HostError.NotConnected)
}
