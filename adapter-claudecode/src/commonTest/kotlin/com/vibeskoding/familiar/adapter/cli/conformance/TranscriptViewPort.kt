package com.vibeskoding.familiar.adapter.cli.conformance

import com.vibeskoding.familiar.adapter.cli.transcriptView
import com.vibeskoding.familiar.core.transcript.TranscriptItem
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** The corpus function `transcriptView` for the Kotlin runner: the records as the library parses them, and back. */
internal object TranscriptViewPort {
    fun call(args: List<Json>): Observation {
        val records = (args.getOrNull(0) as? Json.Arr)?.items
            ?: throw InputShapeException("argument 0 must be an array of records")
        return Observation.Ok(Json.Arr(transcriptView(records.map { it.toElement() }).map { it.toJson() }))
    }

    private fun Json.toElement(): JsonElement = when (this) {
        Json.Null -> JsonNull
        is Json.Bool -> JsonPrimitive(value)
        is Json.Num -> JsonPrimitive(value)
        is Json.Str -> JsonPrimitive(value)
        is Json.Arr -> JsonArray(items.map { it.toElement() })
        is Json.Obj -> JsonObject(fields.mapValues { it.value.toElement() })
    }

    private fun TranscriptItem.toJson(): Json = when (this) {
        is TranscriptItem.Prompt -> item(
            "user",
            "text" to Json.Str(text),
            "images" to Json.Num(images.toDouble()),
            "imagePaths" to Json.Arr(imagePaths.map(Json::Str)),
            "files" to Json.Arr(files.map(Json::Str)),
        )

        is TranscriptItem.Reply -> item("assistant", "block" to Json.Str("text"), "text" to Json.Str(text))

        is TranscriptItem.Thinking -> item("assistant", "block" to Json.Str("thinking"))

        is TranscriptItem.ToolCall -> item("assistant", "block" to Json.Str("tool"))

        is TranscriptItem.Compaction -> item("compaction")

        is TranscriptItem.Unsupported -> item("unsupported")

        is TranscriptItem.Notice -> item("notice", "variant" to Json.Str(variant.key))

        is TranscriptItem.Shell -> item("shell", "stream" to Json.Str(stream.key))

        is TranscriptItem.Interrupted -> item("interrupted")

        is TranscriptItem.Failure -> item("error")
    }

    private fun TranscriptItem.item(kind: String, vararg fields: Pair<String, Json>): Json = Json.Obj(
        mapOf("kind" to Json.Str(kind), "record" to Json.Num(record.toDouble()), *fields),
    )
}
