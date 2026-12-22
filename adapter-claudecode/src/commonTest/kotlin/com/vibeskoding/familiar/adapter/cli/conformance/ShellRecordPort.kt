package com.vibeskoding.familiar.adapter.cli.conformance

import com.vibeskoding.familiar.adapter.cli.ShellRecord
import com.vibeskoding.familiar.adapter.cli.shellRecord

/**
 * The corpus function `shellRecord` for the Kotlin runner. The argument is any JSON value; only a string reaches the
 * port, and every other value is plain user text (`null`), as FORMAT.md says.
 */
internal object ShellRecordPort {
    fun call(args: List<Json>): Observation = Observation.Ok(
        when (val record = args.getOrNull(0).asText()?.let(::shellRecord)) {
            null -> Json.Null

            is ShellRecord.Input -> Json.Obj(mapOf("kind" to Json.Str("input"), "command" to Json.Str(record.command)))

            is ShellRecord.Output -> Json.Obj(
                mapOf(
                    "kind" to Json.Str("output"),
                    "stdout" to Json.Str(record.stdout),
                    "stderr" to Json.Str(record.stderr),
                ),
            )
        },
    )
}
