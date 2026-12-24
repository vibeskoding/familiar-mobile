package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.cache.IsoUtc
import com.vibeskoding.familiar.core.session.ContextUse
import com.vibeskoding.familiar.core.transcript.ConversationSignal
import com.vibeskoding.familiar.core.transcript.NoticeVariant
import com.vibeskoding.familiar.core.transcript.TranscriptItem
import com.vibeskoding.familiar.core.transcript.toolKindOf
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

private const val USUAL_CONTEXT_TOKENS = 200_000L
private const val LARGE_CONTEXT_TOKENS = 1_000_000L
private const val LARGE_CONTEXT_MARK = "[1m]"

/** The model name of a line the program wrote itself: no request filled the context. */
private const val NO_MODEL = "<synthetic>"

/** Reasons to stop that hand the work to a tool or go on by themselves; every other reason ends the turn. */
private val GOES_ON = setOf("tool_use", "pause_turn")

private val INPUT_TOKENS = listOf("input_tokens", "cache_read_input_tokens", "cache_creation_input_tokens")

/** What the parsed line [record], drawn as [items], proves about the turn and the context. O(blocks of the line). */
internal fun signalsOf(record: JsonObject, items: List<TranscriptItem>): List<ConversationSignal> {
    val at = record["timestamp"].string()?.let(IsoUtc::parseMillis)
    return when (record["type"].string()) {
        "user" -> toolResults(record).keys.map { ConversationSignal.Answered(at, it) } + ownTurn(at, items)
        "assistant" -> replySignals(at, record, items)
        "system" -> systemSignals(at, record)
        "attachment" -> startOrEnd(at, items)
        else -> emptyList()
    }
}

/** A message that is a line of its own starts a new turn, so whatever ran before it is over. */
private fun ownTurn(at: Long?, items: List<TranscriptItem>): List<ConversationSignal> {
    val isMessage = items.any { it is TranscriptItem.Prompt }
    return listOfNotNull(ConversationSignal.Ended(at).takeIf { isMessage }) + startOrEnd(at, items)
}

private fun startOrEnd(at: Long?, items: List<TranscriptItem>): List<ConversationSignal> = items.mapNotNull {
    when (it) {
        is TranscriptItem.Prompt -> ConversationSignal.Prompted(at)

        is TranscriptItem.Interrupted, is TranscriptItem.Failure -> ConversationSignal.Ended(at)

        // The end of a background task wakes the agent; a command of the program itself does not.
        is TranscriptItem.Notice -> ConversationSignal.Prompted(at).takeIf { _ -> it.variant == NoticeVariant.Task }

        is TranscriptItem.Reply, is TranscriptItem.Thinking, is TranscriptItem.ToolCall, is TranscriptItem.Shell,
        is TranscriptItem.Compaction, is TranscriptItem.Unsupported,
        -> null
    }
}

private fun replySignals(at: Long?, record: JsonObject, items: List<TranscriptItem>): List<ConversationSignal> {
    if (record["isApiErrorMessage"].isTrue()) return startOrEnd(at, items)
    val message = record["message"] as? JsonObject
    val calls = toolSteps(record).filter { it.id.isNotEmpty() }
        .map { ConversationSignal.Called(at, it.id, toolKindOf(it.name)) }
    val reason = message?.get("stop_reason").string()
    val turn = when {
        calls.isNotEmpty() -> calls
        reason == null || reason in GOES_ON -> listOf(ConversationSignal.Wrote(at))
        else -> listOf(ConversationSignal.Ended(at))
    }
    return listOfNotNull(message?.let { spentOf(at, it) }) + turn +
        listOfNotNull(message?.let(::contextOf)?.let { ConversationSignal.Filled(at, it) })
}

/** How much the agent wrote in [message]; without the id of the message it could be counted twice. */
private fun spentOf(at: Long?, message: JsonObject): ConversationSignal? {
    val id = message["id"].string()
    val tokens = (message["usage"] as? JsonObject)?.get("output_tokens").count()
    return if (id == null || tokens == 0L) null else ConversationSignal.Spent(at, id, tokens)
}

private fun systemSignals(at: Long?, record: JsonObject): List<ConversationSignal> = when (record["subtype"].string()) {
    "compact_boundary" -> listOf(ConversationSignal.Filled(at, use = null))
    "turn_duration" -> listOf(ConversationSignal.Ended(at))
    else -> emptyList()
}

/** What the request of [message] sent and kept: that is what the context holds now. */
private fun contextOf(message: JsonObject): ContextUse? {
    val model = message["model"].string()
    val usage = (message["usage"] as? JsonObject).takeIf { model != NO_MODEL }
    val used = INPUT_TOKENS.sumOf { usage?.get(it).count() }
    val isLarge = used > USUAL_CONTEXT_TOKENS || model?.contains(LARGE_CONTEXT_MARK) == true
    return if (used > 0L) ContextUse(used, if (isLarge) LARGE_CONTEXT_TOKENS else USUAL_CONTEXT_TOKENS) else null
}

/** A number of tokens; anything else counts as none, and so does a number no context can have. */
private fun JsonElement?.count(): Long =
    (this as? JsonPrimitive)?.takeUnless { it.isString }?.longOrNull?.takeIf { it in 0L..Int.MAX_VALUE } ?: 0L
