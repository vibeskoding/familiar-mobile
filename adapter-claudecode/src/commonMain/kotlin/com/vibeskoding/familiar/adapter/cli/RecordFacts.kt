package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.cache.IsoUtc
import com.vibeskoding.familiar.core.transcript.AgentTally
import com.vibeskoding.familiar.core.transcript.CompactionFacts
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

// Facts that a record carries beside its message. Each is untrusted: one of another type counts as absent.

/** What the compaction boundary [line] says; the program writes the token counts before and after it. */
internal fun compactionOf(line: JsonObject): CompactionFacts {
    val facts = line["compactMetadata"] as? JsonObject
    return CompactionFacts(
        isAuto = facts?.get("trigger").string() == "auto",
        before = facts?.get("preTokens").amount(),
        after = facts?.get("postTokens").amount(),
        atMillis = line["timestamp"].string()?.let(IsoUtc::parseMillis),
    )
}

/** The summary the record [line] holds after a compaction, else `null`. */
internal fun summaryOf(line: JsonObject): String? = if (line["isCompactSummary"].isTrue()) {
    line.messageContent().let { content -> content.string() ?: (content as? JsonArray)?.texts() }?.ifBlank { null }
} else {
    null
}

/** What the agent used whose result the record [line] is; `null` when it is no agent's or says nothing of it. */
internal fun agentTallyOf(line: JsonObject): AgentTally? {
    val facts = line["toolUseResult"] as? JsonObject
    val tally = AgentTally(
        tools = facts?.get("totalToolUseCount").amount(),
        tokens = facts?.get("totalTokens").amount(),
        millis = facts?.get("totalDurationMs").amount(),
    )
    return tally.takeUnless { it == AgentTally(null, null, null) }
}

private fun JsonElement?.amount(): Long? =
    (this as? JsonPrimitive)?.takeUnless { it.isString }?.longOrNull?.takeIf { it >= 0L }
