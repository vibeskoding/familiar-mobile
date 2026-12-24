package com.vibeskoding.familiar.adapter.cli

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

/**
 * The tree of [line], or `null` when it is not one JSON document (RFC 8259, at most [MAX_JSON_DEPTH] deep). The strict
 * scan runs first because the library also takes bare words. Time and space O(n).
 */
internal fun jsonTree(line: String): JsonElement? = try {
    line.takeIf { StrictJsonScanner(it).isValid() }?.let(Json::parseToJsonElement)
} catch (expected: SerializationException) {
    null
}
