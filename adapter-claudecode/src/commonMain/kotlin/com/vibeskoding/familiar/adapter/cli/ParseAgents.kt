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

/** The JSON tree of [text], or `null` when it is not JSON. Tree API only: no serializers, no polymorphism. */
private fun readTree(text: String): JsonElement? = try {
    Json.parseToJsonElement(text)
} catch (expected: SerializationException) {
    null
}

/**
 * The entries of the agent list command's JSON output (a JSON array) that are objects, in order, with every field kept
 * as received so a newer CLI's extra fields survive. Entries that are not objects (`null`, numbers, strings, arrays)
 * are dropped. The text is untrusted: it is refused above [MAX_AGENTS_OUTPUT_CHARS] and read as a tree only, so no
 * type named by the text is ever instantiated. The library's own nesting limit (between 300 and 500 levels) turns
 * deeper input into [AgentsError.NotJson]. Its grammar is looser than RFC 8259: a bare word such as `NaN` or `abc`
 * reads as a primitive and a raw control character is accepted inside a string, so a value must be validated by type
 * where it is used.
 *
 * Time and space O(n) for n = text length, n at most [MAX_AGENTS_OUTPUT_CHARS].
 */
internal fun parseAgents(stdout: String): Outcome<List<JsonObject>, AgentsError> = when {
    stdout.length > MAX_AGENTS_OUTPUT_CHARS -> Outcome.Failure(AgentsError.TooLarge(MAX_AGENTS_OUTPUT_CHARS))

    else -> when (val tree = readTree(stdout)) {
        null -> Outcome.Failure(AgentsError.NotJson)
        is JsonArray -> Outcome.Success(tree.filterIsInstance<JsonObject>())
        is JsonObject, is JsonPrimitive -> Outcome.Failure(AgentsError.NotArray)
    }
}
