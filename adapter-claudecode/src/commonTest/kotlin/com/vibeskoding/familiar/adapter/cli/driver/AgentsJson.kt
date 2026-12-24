package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.core.session.SessionRow
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** What the list command of the CLI prints for [rows]. */
internal fun agentsJson(rows: List<SessionRow>): String = JsonArray(
    rows.map { row ->
        JsonObject(
            mapOf(
                "id" to row.id,
                "sessionId" to row.sessionId,
                "kind" to row.kind,
                "pid" to row.pid,
                "state" to row.state,
                "status" to row.status,
                "waitingFor" to row.waitingFor,
            ).mapNotNull { (name, value) -> jsonOf(value)?.let { name to it } }.toMap(),
        )
    },
).toString()

private fun jsonOf(value: Any?): JsonPrimitive? = when (value) {
    null -> null
    is Number -> JsonPrimitive(value)
    else -> JsonPrimitive(value.toString())
}
