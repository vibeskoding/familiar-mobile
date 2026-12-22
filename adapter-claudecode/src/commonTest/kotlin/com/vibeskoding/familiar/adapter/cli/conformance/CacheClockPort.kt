package com.vibeskoding.familiar.adapter.cli.conformance

import com.vibeskoding.familiar.core.cache.CacheClock
import com.vibeskoding.familiar.core.cache.CacheTtl
import com.vibeskoding.familiar.core.cache.EntryKind
import com.vibeskoding.familiar.core.cache.IsoUtc
import com.vibeskoding.familiar.core.cache.TranscriptEntry
import com.vibeskoding.familiar.core.cache.cacheClock
import com.vibeskoding.familiar.core.session.SessionState

/**
 * The corpus function `cacheClock` for the Kotlin runner: reads the case's JSON the way the host's transcript is read
 * (a field of the wrong JSON type counts as absent, FORMAT.md "Wrong types") and calls the real port.
 */
internal object CacheClockPort {
    private const val TYPE_ASSISTANT = "assistant"
    private const val TYPE_SYSTEM = "system"
    private const val SUBTYPE_COMPACT_BOUNDARY = "compact_boundary"
    private const val MODEL_SYNTHETIC = "<synthetic>"

    fun call(args: List<Json>): Observation {
        val records = (args.getOrNull(0) as? Json.Arr)?.items
            ?: throw InputShapeException("argument 0 must be an array of records")
        val now = args.getOrNull(1).asText()?.let(IsoUtc::parseMillis)
            ?: throw InputShapeException("argument 1 must be an ISO UTC timestamp")
        val context = (args.getOrNull(2) as? Json.Obj)?.fields.orEmpty()
        val clock = cacheClock(
            entries = records.map(::entryOf),
            nowMs = now,
            hostOffsetMs = context["hostOffsetMs"].asWholeNumber() ?: 0L,
            sessionState = SessionState.entries.firstOrNull { it.key == context["sessionState"].asText() },
        )
        return Observation.Ok(clock.toJson())
    }

    internal fun entryOf(record: Json): TranscriptEntry {
        val fields = (record as? Json.Obj)?.fields ?: return TranscriptEntry(EntryKind.Other)
        val message = (fields["message"] as? Json.Obj)?.fields.orEmpty()
        val usage = (message["usage"] as? Json.Obj)?.fields.orEmpty()
        val split = (usage["cache_creation"] as? Json.Obj)?.fields.orEmpty()
        // Any key makes it the split object, an unknown one included: then the aggregate is ignored.
        val hasSplit = split.isNotEmpty()
        val aggregate = usage["cache_creation_input_tokens"]
        return TranscriptEntry(
            kind = kindOf(fields),
            timestampMs = fields["timestamp"].asText()?.let(IsoUtc::parseMillis),
            isSidechain = fields["isSidechain"] == Json.Bool(true),
            isFailedTurn = fields["isApiErrorMessage"] == Json.Bool(true) ||
                message["model"].asText() == MODEL_SYNTHETIC,
            readTokens = usage["cache_read_input_tokens"].tokens(),
            // Without the split object the aggregate is a write of unknown lifetime, so a 5m one.
            write5mTokens = (if (hasSplit) split["ephemeral_5m_input_tokens"] else aggregate).tokens(),
            write1hTokens = if (hasSplit) split["ephemeral_1h_input_tokens"].tokens() else 0L,
            requestedTtl = CacheTtl.entries.firstOrNull { it.key == fields["promptCacheRequested"].asText() },
        )
    }

    private fun kindOf(fields: Map<String, Json>): EntryKind = when {
        fields["type"].asText() == TYPE_ASSISTANT -> EntryKind.Assistant

        fields["type"].asText() == TYPE_SYSTEM && fields["subtype"].asText() == SUBTYPE_COMPACT_BOUNDARY ->
            EntryKind.CompactBoundary

        else -> EntryKind.Other
    }

    /** A token count is a non-negative integer; anything else counts as 0. */
    private fun Json?.tokens(): Long = asWholeNumber()?.takeIf { it >= 0 } ?: 0L

    internal fun CacheClock.toJson(): Json {
        val (reason, ttl, minutes) = when (this) {
            is CacheClock.Hidden -> Triple(this.reason.key, null, null)
            is CacheClock.Warm -> Triple(null, this.ttl.key, minutesLeft)
            is CacheClock.Cooling -> Triple(null, this.ttl.key, minutesLeft)
            is CacheClock.Cold -> Triple(null, this.ttl.key, 0)
        }
        return Json.Obj(
            mapOf(
                "state" to Json.Str(key),
                "reason" to (reason?.let(Json::Str) ?: Json.Null),
                "ttl" to (ttl?.let(Json::Str) ?: Json.Null),
                "minutes" to (minutes?.let { Json.Num(it.toDouble()) } ?: Json.Null),
            ),
        )
    }
}
