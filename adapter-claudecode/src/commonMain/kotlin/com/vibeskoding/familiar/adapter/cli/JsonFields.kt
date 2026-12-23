package com.vibeskoding.familiar.adapter.cli

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

// Reading a transcript line: a field whose JSON type is not the one a reader wants counts as absent.

/** The text of a JSON string, else `null`. */
internal fun JsonElement?.string(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.content

/** True only for JSON `true`: the string `"true"` and the number 1 are not set flags. */
internal fun JsonElement?.isTrue(): Boolean = this is JsonPrimitive && !isString && content == "true"

/** True for a content block of [type]. */
internal fun JsonElement.isBlock(type: String): Boolean = this is JsonObject && this["type"].string() == type

/** The text of a text block, else `null`. */
internal fun JsonElement.blockText(): String? =
    (this as? JsonObject)?.takeIf { it.isBlock("text") }?.get("text").string()
