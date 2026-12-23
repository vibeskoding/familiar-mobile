package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.text.skipJsSpace
import com.vibeskoding.familiar.core.transcript.NoticeVariant
import com.vibeskoding.familiar.core.transcript.ShellStream
import com.vibeskoding.familiar.core.transcript.TranscriptItem
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

private const val SHELL_PREFIX = "<bash-"

/** A tag is one letter and up to 40 more characters. */
private const val MAX_TAG_CHARS = 41

/** The outer tag of an injected user record to the compact line it is drawn as. */
private val NOTICE_TAGS: Map<String, NoticeVariant> = mapOf(
    "task-notification" to NoticeVariant.Task,
    "local-command-stdout" to NoticeVariant.Output,
    "local-command-stderr" to NoticeVariant.Output,
    "command-name" to NoticeVariant.Command,
    "command-message" to NoticeVariant.Command,
)

/** What a user record draws: a prompt, a notice, a shell half, or nothing. */
internal fun userItems(record: Int, line: JsonObject): List<TranscriptItem> {
    if (line["isMeta"].isTrue() || line["isCompactSummary"].isTrue()) return emptyList()
    val content = line.messageContent()
    return if (content == null) listOf(TranscriptItem.Unsupported(record)) else contentItems(record, content)
}

private fun contentItems(record: Int, content: JsonElement): List<TranscriptItem> {
    val command = content.string()?.takeIf { it.startsWith(SHELL_PREFIX) }
    return when {
        command != null -> shellItem(record, command)?.let(::listOf) ?: promptItems(record, content)

        // A tool result belongs to the row of its call.
        content is JsonArray && content.any { it.isBlock("tool_result") } -> emptyList()

        else -> NOTICE_TAGS[outerTag(content)]
            ?.let { listOf(TranscriptItem.Notice(record, it)) }
            ?: promptItems(record, content)
    }
}

private fun shellItem(record: Int, content: String): TranscriptItem? = shellRecord(content)?.let {
    val stream = when (it) {
        is ShellRecord.Input -> ShellStream.Input
        is ShellRecord.Output -> ShellStream.Output
    }
    TranscriptItem.Shell(record, stream)
}

/** The tag a string, or the first block when that is text, starts with after white space, else empty. */
private fun outerTag(content: JsonElement): String {
    val text = content.string() ?: (content as? JsonArray)?.firstOrNull()?.blockText().orEmpty()
    val open = text.skipJsSpace()
    var end = open + 1
    while (end < text.length && end <= open + MAX_TAG_CHARS && text[end].isTagChar()) end++
    val tagged = text.getOrNull(open) == '<' && text.getOrNull(open + 1) in 'a'..'z' && text.getOrNull(end) == '>'
    return if (tagged) text.substring(open + 1, end) else ""
}

private fun Char.isTagChar(): Boolean = this in 'a'..'z' || this == '_' || this == '-'
