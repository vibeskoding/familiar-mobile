package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.transcript.AgentId
import com.vibeskoding.familiar.host.transcript.ConversationLines
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** Which file of a session is read, and how its lines are seen (pattern: strategy). */
internal interface TranscriptSource {
    /** Where the file of [id] lies in its project folder, for a shell. The id is only letters, digits, `-` and `_`. */
    fun pathOf(id: SessionId): String

    fun view(lines: List<TranscriptLine>): ConversationLines
}

/** The conversation of the session itself. What its agents wrote is not part of it. */
internal object MainTranscript : TranscriptSource {
    override fun pathOf(id: SessionId): String = "'${id.value}.jsonl'"

    override fun view(lines: List<TranscriptLine>): ConversationLines = conversationView(lines)
}

/** The conversation of [agent]. Its lines carry the mark that keeps them out of the one of the session. */
internal class AgentTranscript(private val agent: AgentId) : TranscriptSource {
    override fun pathOf(id: SessionId): String = "'${id.value}/subagents/agent-${agent.value}.jsonl'"

    override fun view(lines: List<TranscriptLine>): ConversationLines =
        conversationView(lines.map { it.withoutMark() }) { record -> record.withoutMark() }

    private fun TranscriptLine.withoutMark(): TranscriptLine = when (this) {
        is TranscriptLine.Whole -> this
        is TranscriptLine.Large -> copy(head = head.replace("\"$MARK\":true,", ""))
    }

    private fun JsonElement.withoutMark(): JsonElement = if (this is JsonObject) JsonObject(this - MARK) else this

    private companion object {
        const val MARK = "isSidechain"
    }
}
