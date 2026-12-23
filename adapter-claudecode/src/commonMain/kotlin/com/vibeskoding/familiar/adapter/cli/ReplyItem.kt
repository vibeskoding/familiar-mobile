package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.transcript.TranscriptItem
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

private val THINKING_BLOCKS = setOf("thinking", "redacted_thinking")
private val TOOL_BLOCKS = setOf("tool_use", "server_tool_use", "mcp_tool_use")

/** What an assistant record draws: a failure, the kind of its first block, or nothing. */
internal fun assistantItem(record: Int, line: JsonObject): TranscriptItem? {
    val content = line.messageContent()
    return when {
        line["isApiErrorMessage"].isTrue() -> TranscriptItem.Failure(record)
        content == null -> TranscriptItem.Unsupported(record)
        content is JsonArray -> blockItem(record, content)
        else -> TranscriptItem.Reply(record, content.string().orEmpty())
    }
}

/** The first block of a reply decides what the record is; a reply with no block is nothing. */
private fun blockItem(record: Int, blocks: JsonArray): TranscriptItem? {
    if (blocks.isEmpty()) return null
    val type = (blocks.first() as? JsonObject)?.get("type").string()
    return when (type) {
        "text" -> TranscriptItem.Reply(record, replyText(blocks))
        in THINKING_BLOCKS -> TranscriptItem.Thinking(record)
        in TOOL_BLOCKS -> TranscriptItem.ToolCall(record)
        else -> TranscriptItem.Unsupported(record)
    }
}

private fun replyText(blocks: JsonArray): String = blocks
    .filter { it.isBlock("text") }
    .joinToString("\n\n") { it.blockText().orEmpty() }
