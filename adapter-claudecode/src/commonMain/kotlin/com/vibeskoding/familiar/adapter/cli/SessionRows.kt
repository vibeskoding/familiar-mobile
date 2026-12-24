package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.session.SessionRow
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** The whole number of a JSON number, else `null`; a fraction, an exponent or a text in quotes is not one. */
private fun JsonElement?.wholeNumber(): Long? =
    (this as? JsonPrimitive)?.takeIf { !it.isString }?.content?.toLongOrNull()

/**
 * One entry of the agent list as a row. Every field is optional and a field of another type counts as absent, so an
 * entry of a newer CLI still gives a row. O(1).
 */
internal fun sessionRowOf(entry: JsonObject): SessionRow = SessionRow(
    id = entry["id"].string(),
    sessionId = entry["sessionId"].string(),
    cwd = entry["cwd"].string(),
    name = entry["name"].string(),
    startedAt = entry["startedAt"].wholeNumber(),
    kind = entry["kind"].string(),
    state = entry["state"].string(),
    status = entry["status"].string(),
    waitingFor = entry["waitingFor"].string(),
    pid = entry["pid"].wholeNumber(),
)
