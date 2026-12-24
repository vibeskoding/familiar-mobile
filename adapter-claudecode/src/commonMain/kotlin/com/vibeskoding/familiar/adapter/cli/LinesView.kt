package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.transcript.ConversationEntry
import com.vibeskoding.familiar.core.transcript.ConversationSignal
import com.vibeskoding.familiar.core.transcript.LineLink
import com.vibeskoding.familiar.core.transcript.ShellStream
import com.vibeskoding.familiar.core.transcript.ToolResult
import com.vibeskoding.familiar.core.transcript.TranscriptItem
import com.vibeskoding.familiar.host.transcript.ConversationLines
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject

/**
 * The view of [lines]. What each line is drawn as is the rule of [transcriptView]; this adds the text and the tool
 * calls behind it. [prepare] changes a line after it was parsed. A line that is not JSON draws nothing. Time and space
 * O(total characters).
 */
internal fun conversationView(
    lines: List<TranscriptLine>,
    prepare: (JsonElement) -> JsonElement = { it },
): ConversationLines {
    val records = lines.map {
        (it as? TranscriptLine.Whole)?.let { whole -> jsonTree(whole.text) }?.let(prepare) ?: JsonNull
    }
    val items = transcriptView(records).groupBy { it.record }
    val entries = mutableListOf<ConversationEntry>()
    val results = mutableMapOf<String, ToolResult>()
    val signals = mutableListOf<ConversationSignal>()
    val links = mutableListOf<LineLink>()
    lines.forEachIndexed { index, line ->
        val record = (records[index] as? JsonObject)?.takeUnless { it["isSidechain"].isTrue() }
        when {
            line is TranscriptLine.Large -> addLarge(line, entries, results)

            record != null -> {
                entries += entriesOf(line.offset, index, record, items[index].orEmpty())
                if (record["type"].string() == "user") results += toolResults(record)
                signals += signalsOf(record, items[index].orEmpty())
                linkOf(line.offset, record, items[index].orEmpty())?.let(links::add)
            }
        }
    }
    return ConversationLines(entries, results, signals, links)
}

/** A message taken in the middle of a turn is an attachment and never the start of a branch. */
private fun linkOf(offset: Long, record: JsonObject, items: List<TranscriptItem>): LineLink? {
    val isMessage = record["type"].string() == "user" && items.any { it is TranscriptItem.Prompt }
    val canBranch = isMessage || items.any { it is TranscriptItem.Compaction }
    return record["uuid"].string()?.let { LineLink(offset, it, record["parentUuid"].string(), canBranch) }
}

private fun entriesOf(
    offset: Long,
    index: Int,
    record: JsonObject,
    items: List<TranscriptItem>,
): List<ConversationEntry> {
    val steps = if (record["type"].string() == "assistant") toolSteps(record) else emptyList()
    // A blank text before a call draws nothing by the rule; the call must still be seen.
    val drawn = items.ifEmpty { if (steps.isEmpty()) emptyList() else listOf(TranscriptItem.ToolCall(index)) }
    val summary = summaryOf(record)?.let { ConversationEntry.Summary(offset, it) }
    return listOfNotNull(summary) + drawn.map { item ->
        val compaction = if (item is TranscriptItem.Compaction) compactionOf(record) else null
        ConversationEntry.Said(offset, item, bodyOf(item, record), steps, compaction)
    }
}

private fun bodyOf(item: TranscriptItem, record: JsonObject): String? = when (item) {
    is TranscriptItem.Thinking -> thinkingOf(record)

    is TranscriptItem.Notice -> record.messageContent()
        .let { it.string() ?: (it as? JsonArray)?.texts() }
        ?.let { noticeText(item.variant, it) }

    is TranscriptItem.Shell -> shellBody(item.stream, record)

    is TranscriptItem.Prompt, is TranscriptItem.Reply, is TranscriptItem.ToolCall, is TranscriptItem.Compaction,
    is TranscriptItem.Unsupported, is TranscriptItem.Interrupted, is TranscriptItem.Failure,
    -> null
}

internal fun JsonArray.texts(): String = mapNotNull { it.blockText() }.joinToString("\n\n")

private fun thinkingOf(record: JsonObject): String? = (record.messageContent() as? JsonArray).orEmpty()
    .mapNotNull { (it as? JsonObject)?.get("thinking").string() }
    .joinToString("\n\n")
    .ifBlank { null }

private fun shellBody(stream: ShellStream, record: JsonObject): String? {
    val shell = record.messageContent().string()?.let(::shellRecord)
    return when (stream) {
        ShellStream.Input -> (shell as? ShellRecord.Input)?.command

        ShellStream.Output -> (shell as? ShellRecord.Output)
            ?.let { listOf(it.stdout, it.stderr).filter(String::isNotEmpty).joinToString("\n") }
    }
}

private val TYPE_NAME = Regex(""""type":"([a-z_]+)"""")
private val RESULT_ID = Regex(""""tool_use_id":"([^"\\]+)"""")

/** Types of messages and content blocks: the first other type in a line's head is the type of the line itself. */
private val INNER_TYPES = TOOL_BLOCKS + THINKING_BLOCKS + setOf("text", "image", "document", "message", "tool_result")

/** A line too large to parse is told by its first bytes: a tool result, a message, or bookkeeping (nothing). */
private fun addLarge(
    line: TranscriptLine.Large,
    entries: MutableList<ConversationEntry>,
    results: MutableMap<String, ToolResult>,
) {
    val type = TYPE_NAME.findAll(line.head).map { it.groupValues[1] }.firstOrNull { it !in INNER_TYPES }
    val call = RESULT_ID.find(line.head)?.groupValues?.get(1)
    when {
        type != "user" && type != "assistant" -> Unit
        "\"isSidechain\":true" in line.head -> Unit
        type == "user" && call != null -> results[call] = ToolResult("", omittedBytes = line.bytes)
        else -> entries += ConversationEntry.Large(line.offset, line.bytes)
    }
}
