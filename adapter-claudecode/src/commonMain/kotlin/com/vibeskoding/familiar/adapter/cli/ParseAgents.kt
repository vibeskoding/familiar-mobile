package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.result.Outcome
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Longest accepted output of the agent list, in UTF-16 code units. A row is a few hundred characters, so this holds
 * thousands of sessions; anything longer is refused, never parsed.
 */
internal const val MAX_AGENTS_OUTPUT_CHARS: Int = 1024 * 1024

/**
 * The JSON tree of [text], or `null` when it is not JSON. [StrictJsonScanner] decides what JSON is (RFC 8259), because
 * the library's reader also accepts bare words and raw control characters; the library then only builds the tree and
 * enforces its nesting limit. Tree API only: no serializers, no polymorphism.
 */
internal fun readTree(text: String): JsonElement? = if (!StrictJsonScanner(text).isValid()) {
    null
} else {
    try {
        Json.parseToJsonElement(text)
    } catch (expected: SerializationException) {
        null
    }
}

/**
 * The entries of the agent list command's JSON output (a JSON array) that are objects, in order, with every field kept
 * as received so a newer CLI's extra fields survive. Entries that are not objects (`null`, numbers, strings, arrays)
 * are dropped. The text is untrusted: it is refused above [MAX_AGENTS_OUTPUT_CHARS] and read as a tree only, so no
 * type named by the text is ever instantiated. Text that is not valid RFC 8259 JSON is [AgentsError.NotJson], the same
 * answer as the reference (`JSON.parse`): a bare word, a number such as `01` or `0x10`, a raw control character in a
 * string, a trailing comma, a comment or content after the value never reaches a caller as a value. Nesting deeper than
 * [MAX_JSON_DEPTH] (256) is [AgentsError.NotJson] too, in both runners; the library's own limit (about 400) is never
 * reached.
 *
 * Time O(n) and space O(n) for n = text length, n at most [MAX_AGENTS_OUTPUT_CHARS]: the grammar check is one pass
 * (see [StrictJsonScanner]) and the tree is the output.
 */
internal fun parseAgents(stdout: String): Outcome<List<JsonObject>, AgentsError> = when {
    stdout.length > MAX_AGENTS_OUTPUT_CHARS -> Outcome.Failure(AgentsError.TooLarge(MAX_AGENTS_OUTPUT_CHARS))

    else -> when (val tree = readTree(stdout)) {
        null -> Outcome.Failure(AgentsError.NotJson)
        is JsonArray -> Outcome.Success(tree.filterIsInstance<JsonObject>())
        is JsonObject, is JsonPrimitive -> Outcome.Failure(AgentsError.NotArray)
    }
}
