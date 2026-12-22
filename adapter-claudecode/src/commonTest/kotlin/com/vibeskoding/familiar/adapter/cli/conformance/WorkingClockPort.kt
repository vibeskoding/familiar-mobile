package com.vibeskoding.familiar.adapter.cli.conformance

import com.vibeskoding.familiar.adapter.cli.conformance.CacheClockPort.toJson
import com.vibeskoding.familiar.core.cache.IsoUtc
import com.vibeskoding.familiar.core.cache.TurnState
import com.vibeskoding.familiar.core.cache.workingClock

/**
 * The corpus function `workingClock` for the Kotlin runner. The context's `working` counts only as JSON `true`; any
 * other
 * value, a wrong type included, is a turn that is not working (FORMAT.md, "Prompt-cache clock while a turn works").
 */
internal object WorkingClockPort {
    fun call(args: List<Json>): Observation {
        val records = (args.getOrNull(0) as? Json.Arr)?.items
            ?: throw InputShapeException("argument 0 must be an array of records")
        val now = args.getOrNull(1).asText()?.let(IsoUtc::parseMillis)
            ?: throw InputShapeException("argument 1 must be an ISO UTC timestamp")
        val context = (args.getOrNull(2) as? Json.Obj)?.fields.orEmpty()
        val turn = if (context["working"] == Json.Bool(true)) {
            TurnState.Working
        } else {
            TurnState.Idle(now, context["hostOffsetMs"].asWholeNumber() ?: 0L)
        }
        val clock = workingClock(records.map(CacheClockPort::entryOf), turn)
        return Observation.Ok(clock.toJson())
    }
}
