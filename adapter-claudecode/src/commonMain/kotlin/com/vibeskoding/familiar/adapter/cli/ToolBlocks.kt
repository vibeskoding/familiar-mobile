package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.transcript.ToolField
import com.vibeskoding.familiar.core.transcript.ToolResult
import com.vibeskoding.familiar.core.transcript.ToolStep
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

private const val TOOL_RESULT = "tool_result"

/**
 * Every tool call of the assistant record [line], in order. A person decides and judges by the input, so each field is
 * kept: a text as it is, any other value as its JSON, and an input that is no object as one field without a name.
 */
internal fun toolSteps(line: JsonObject): List<ToolStep> = (line.messageContent() as? JsonArray).orEmpty()
    .filterIsInstance<JsonObject>()
    .filter { it["type"].string() in TOOL_BLOCKS }
    .map(::toolStep)

private fun toolStep(block: JsonObject): ToolStep {
    val name = block["name"].string().orEmpty()
    val edits = editsOf(name, block["input"] as? JsonObject)
    return ToolStep(block["id"].string().orEmpty(), name, inputOf(block["input"]), edits.edits, edits.fields)
}

private fun inputOf(input: JsonElement?): List<ToolField> = when (input) {
    null, JsonNull -> emptyList()
    is JsonObject -> input.map { (name, value) -> ToolField(name, value.asWritten()) }
    is JsonArray, is JsonPrimitive -> listOf(ToolField("", input.asWritten()))
}

private fun JsonElement.asWritten(): String = string() ?: toString()

/**
 * The tool results of the user record [line] by the id of their call; a result without an id belongs to no call. What
 * the record says about a changed file or an agent is the only result's: among several it would be a guess.
 */
internal fun toolResults(line: JsonObject): Map<String, ToolResult> {
    val blocks = (line.messageContent() as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
        .filter { it.isBlock(TOOL_RESULT) }
    val results = blocks.mapNotNull { block -> block["tool_use_id"].string()?.let { it to resultOf(block) } }.toMap()
    return if (blocks.size == 1) {
        results.mapValues { (_, result) ->
            result.copy(patch = patchOf(line), agent = agentTallyOf(line), isLaunch = startedAgent(line))
        }
    } else {
        results
    }
}

/** The text of a result. A block that is neither text nor picture is kept as its JSON: nothing is dropped unseen. */
private fun resultOf(block: JsonObject): ToolResult {
    val content = block["content"]
    val parts = (content as? JsonArray).orEmpty()
    val text = when (content) {
        null, JsonNull -> ""
        is JsonArray -> parts.filterNot { it.isBlock("image") }.joinToString("\n") { it.blockText() ?: it.toString() }
        is JsonObject, is JsonPrimitive -> content.asWritten()
    }
    // A hidden block is never dropped from a result: it is shown apart from the output (US-189.3).
    val split = splitHidden(text)
    val note = split.blocks.joinToString("\n\n").takeIf { split.blocks.isNotEmpty() }
    return ToolResult(split.kept, parts.count { it.isBlock("image") }, block["is_error"].isTrue(), note = note)
}
