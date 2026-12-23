package com.vibeskoding.familiar.adapter.cli.conformance

import com.vibeskoding.familiar.adapter.cli.AgentsError
import com.vibeskoding.familiar.adapter.cli.ArgvError
import com.vibeskoding.familiar.adapter.cli.CaseSensitivity
import com.vibeskoding.familiar.adapter.cli.attachIdFrom
import com.vibeskoding.familiar.adapter.cli.cwdForProjectDir
import com.vibeskoding.familiar.adapter.cli.encodeProjectDir
import com.vibeskoding.familiar.adapter.cli.moveToBackgroundArgs
import com.vibeskoding.familiar.adapter.cli.newSessionArgs
import com.vibeskoding.familiar.adapter.cli.parseAgents
import com.vibeskoding.familiar.adapter.cli.renameArgs
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.session.stateOf
import com.vibeskoding.familiar.core.text.cleanName
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/** What a call did: returned a value, or failed with a language-neutral error code of the corpus. */
internal sealed interface Observation {
    data class Ok(val value: Json) : Observation

    data class Error(val code: String) : Observation
}

/** The call of one corpus function with the decoded `input` of a case. */
internal typealias CorpusFunction = (List<Json>) -> Observation

/** The case does not fit the function's parameters: a defect of the adapter or of the corpus, not a result. */
internal class InputShapeException(message: String) : Exception(message)

/** Corpus functions with a Kotlin port, by name. A corpus function that is not here must be in [NOT_PORTED]. */
internal object Ported {
    /** Corpus functions without a port yet, each with the reason; the runner reports their cases as skipped. */
    val NOT_PORTED: Map<String, String> = emptyMap()

    val functions: Map<String, CorpusFunction> = mapOf(
        "stateOf" to { args -> text(stateOf(args.optional(0)?.toRow()).key) },
        "cleanName" to { args -> text(cleanName(args.textOrNull(0))) },
        "encodeProjectDir" to { args -> text(encodeProjectDir(args.text(0))) },
        "cwdForProjectDir" to { args ->
            nullableText(cwdForProjectDir(args.text(0), args.textList(1), caseSensitivityOf(args.optional(2))))
        },
        "parseAgents" to { args -> agents(parseAgents(args.text(0))) },
        "attachIdFrom" to { args -> nullableText(attachIdFrom(args.textOrNull(0))) },
        "newSessionArgs" to { args ->
            Observation.Ok(Json.Arr(newSessionArgs(args.text(0), args.textOrNull(1)).map(Json::Str)))
        },
        "moveToBackgroundArgs" to { args -> argv(moveToBackgroundArgs(args.row(0), args.textOrNull(1))) },
        "renameArgs" to { args -> argv(renameArgs(args.textOrNull(0), args.textOrNull(1))) },
        "cacheClock" to CacheClockPort::call,
        "workingClock" to WorkingClockPort::call,
        "shellRecord" to ShellRecordPort::call,
        "renderDetect" to RenderDetectPort::call,
        "transcriptView" to TranscriptViewPort::call,
        "digestParse" to DigestPort::parse,
        "digestBlock" to DigestPort::block,
        "digestRows" to DigestPort::rows,
    )

    /** Only JSON `true` folds case; any other value, a wrong type included, does not (FORMAT.md, "Wrong types"). */
    private fun caseSensitivityOf(fold: Json?): CaseSensitivity =
        if (fold == Json.Bool(true)) CaseSensitivity.Insensitive else CaseSensitivity.Sensitive

    private fun text(value: String): Observation = Observation.Ok(Json.Str(value))

    private fun nullableText(value: String?): Observation = Observation.Ok(value?.let(Json::Str) ?: Json.Null)

    private fun agents(outcome: Outcome<List<JsonObject>, AgentsError>): Observation = when (outcome) {
        is Outcome.Success -> Observation.Ok(Json.Arr(outcome.value.map { it.toJson() }))

        is Outcome.Failure -> Observation.Error(
            when (outcome.error) {
                AgentsError.NotJson -> "invalid-json"
                AgentsError.NotArray -> "not-array"
                is AgentsError.TooLarge -> "too-large"
            },
        )
    }

    /** The library's tree as the corpus tree, so the comparison with the expectation needs no library type. */
    private fun JsonElement.toJson(): Json = when (this) {
        is JsonObject -> Json.Obj(mapValues { it.value.toJson() })

        is JsonArray -> Json.Arr(map { it.toJson() })

        is JsonNull -> Json.Null

        is JsonPrimitive -> when {
            isString -> Json.Str(content)
            booleanOrNull != null -> Json.Bool(content == "true")
            else -> Json.Num(content.toDouble())
        }
    }

    private fun argv(outcome: Outcome<List<String>, ArgvError>): Observation = when (outcome) {
        is Outcome.Success -> Observation.Ok(Json.Arr(outcome.value.map(Json::Str)))

        is Outcome.Failure -> Observation.Error(
            when (outcome.error) {
                ArgvError.InvalidSessionId -> "invalid-session-id"
                ArgvError.EmptyName -> "empty-name"
            },
        )
    }

    /** The argument at [index] as the call would see it: `null` for an omitted trailing argument and for JSON null. */
    private fun List<Json>.optional(index: Int): Json? = getOrNull(index)?.takeUnless { it == Json.Null }

    private fun List<Json>.textOrNull(index: Int): String? = optional(index)?.let {
        it.asText() ?: throw InputShapeException("argument $index must be a string or null")
    }

    private fun List<Json>.text(index: Int): String =
        textOrNull(index) ?: throw InputShapeException("argument $index must be a string")

    private fun List<Json>.textList(index: Int): List<String> {
        val items = (optional(index) as? Json.Arr)?.items ?: throw InputShapeException(
            "argument $index must be an array",
        )
        return items.map { it.asText() ?: throw InputShapeException("argument $index must hold strings") }
    }

    private fun List<Json>.row(index: Int): SessionRow =
        optional(index)?.toRow() ?: throw InputShapeException("argument $index must be a session row")

    /** A field of the wrong type reads as absent, which is how the host's untrusted JSON is read. */
    private fun Json.toRow(): SessionRow {
        val fields = (this as? Json.Obj)?.fields ?: throw InputShapeException("a session row must be an object")
        return SessionRow(
            id = fields["id"].asText(),
            sessionId = fields["sessionId"].asText(),
            cwd = fields["cwd"].asText(),
            name = fields["name"].asText(),
            startedAt = fields["startedAt"].asWholeNumber(),
            kind = fields["kind"].asText(),
            state = fields["state"].asText(),
            status = fields["status"].asText(),
            waitingFor = fields["waitingFor"].asText(),
            pid = fields["pid"].asWholeNumber(),
            inPanel = fields["inPanel"] == Json.Bool(true),
            inOtherWindow = fields["inOtherWindow"] == Json.Bool(true),
            endState = fields["endState"].asText(),
            rewoundTo = fields["rewoundTo"].asText(),
            continued = fields["continued"] == Json.Bool(true),
        )
    }
}
