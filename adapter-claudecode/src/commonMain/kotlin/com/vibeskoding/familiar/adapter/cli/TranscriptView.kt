package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.transcript.TranscriptItem
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * The items a chat view draws for [records], the parsed lines of one session's transcript in order (pattern: a pure
 * mapping from host records to domain models). Only user and assistant records, the compaction boundary and a message
 * taken mid-turn are drawn; a sidechain, a meta record, a tool result and every bookkeeping type give nothing. A user
 * or assistant record whose content cannot be read is one [TranscriptItem.Unsupported] each. Which lines belong to the
 * conversation after a rewind is the caller's job. Contract and cases: `conformance/FORMAT.md`, "Transcript view".
 *
 * Records are untrusted host data: a field of the wrong type counts as absent, and no text is ever refused or cut for
 * its size. Time O(n) for n = the total characters of the records: every step is one forward pass. Space O(output).
 */
internal fun transcriptView(records: List<JsonElement>): List<TranscriptItem> = records.flatMapIndexed { index, line ->
    (line as? JsonObject)?.takeUnless { it["isSidechain"].isTrue() }?.let { itemsOf(index, it) }.orEmpty()
}

private fun itemsOf(record: Int, line: JsonObject): List<TranscriptItem> = when (line["type"].string()) {
    "user" -> userItems(record, line)
    "assistant" -> listOfNotNull(assistantItem(record, line))
    "system" -> listOfNotNull(compactionItem(record, line))
    "attachment" -> midTurnItems(record, line)
    else -> emptyList()
}

private fun compactionItem(record: Int, line: JsonObject): TranscriptItem? =
    if (line["subtype"].string() == "compact_boundary") TranscriptItem.Compaction(record) else null

/** A string or an array of blocks, the two shapes of content that can be read, or `null`. */
internal fun JsonElement?.asContent(): JsonElement? = takeIf { it is JsonArray || it.string() != null }

/** The content of the line's message when it can be read, else `null`. */
internal fun JsonObject.messageContent(): JsonElement? = (this["message"] as? JsonObject)?.get("content").asContent()

/** A message a person sent while a turn ran: the program records it as an attachment, not as a user record. */
private fun midTurnItems(record: Int, line: JsonObject): List<TranscriptItem> {
    val attachment = (line["attachment"] as? JsonObject)?.takeIf { it.isPersonsMessage() }
    val prompt = attachment?.get("prompt").asContent()
    return when {
        attachment == null -> emptyList()
        prompt == null -> listOf(TranscriptItem.Unsupported(record))
        else -> promptItems(record, prompt)
    }
}

private fun JsonObject.isPersonsMessage(): Boolean {
    val origin = this["origin"] as? JsonObject
    return this["type"].string() == "queued_command" &&
        this["commandMode"].string() == "prompt" &&
        (origin == null || origin["kind"].string() == "human")
}
