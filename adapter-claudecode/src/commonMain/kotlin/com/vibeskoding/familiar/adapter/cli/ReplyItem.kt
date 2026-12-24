package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.text.isBlankJs
import com.vibeskoding.familiar.core.transcript.TranscriptItem
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

internal val THINKING_BLOCKS = setOf("thinking", "redacted_thinking")
internal val TOOL_BLOCKS = setOf("tool_use", "server_tool_use", "mcp_tool_use")

/** What an assistant record draws: a failure, the kind of its first block, or nothing. */
internal fun assistantItem(record: Int, line: JsonObject): TranscriptItem? {
    val content = line.messageContent()
    return when {
        line["isApiErrorMessage"].isTrue() -> TranscriptItem.Failure(record, failureText(content))
        content == null -> TranscriptItem.Unsupported(record)
        content is JsonArray -> blockItem(record, content)
        else -> replyOf(record, content.string().orEmpty())
    }
}

/** The first block of a reply decides what the record is; a reply with no block is nothing. */
private fun blockItem(record: Int, blocks: JsonArray): TranscriptItem? {
    if (blocks.isEmpty()) return null
    val type = (blocks.first() as? JsonObject)?.get("type").string()
    return when (type) {
        "text" -> textItem(record, blocks)
        in THINKING_BLOCKS -> TranscriptItem.Thinking(record)
        in TOOL_BLOCKS -> TranscriptItem.ToolCall(record)
        else -> TranscriptItem.Unsupported(record)
    }
}

/** The reply of [blocks], whose first is a text block. Without a string it cannot be read: not a blank reply. */
private fun textItem(record: Int, blocks: JsonArray): TranscriptItem? =
    if (blocks.first().blockText() == null) TranscriptItem.Unsupported(record) else replyOf(record, replyText(blocks))

/** A text reply, or `null` when its text is blank: like a blank prompt, it draws nothing. */
private fun replyOf(record: Int, text: String): TranscriptItem? =
    if (text.isBlankJs()) null else TranscriptItem.Reply(record, text)

/** What a failed turn says: a string content, or its text blocks; empty when it has neither. */
private fun failureText(content: JsonElement?): String =
    content.string() ?: (content as? JsonArray)?.let(::replyText).orEmpty()

private fun replyText(blocks: JsonArray): String = blocks
    .filter { it.isBlock("text") }
    .joinToString("\n\n") { it.blockText().orEmpty() }
