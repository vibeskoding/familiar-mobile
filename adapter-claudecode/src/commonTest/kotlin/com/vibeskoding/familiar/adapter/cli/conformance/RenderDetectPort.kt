package com.vibeskoding.familiar.adapter.cli.conformance

import com.vibeskoding.familiar.core.render.RenderInput
import com.vibeskoding.familiar.core.render.renderDetect

/**
 * The corpus function `renderDetect` for the Kotlin runner: a field that is not a string is absent (FORMAT.md, "Wrong
 * types"), and so is the whole input when it is not an object.
 */
internal object RenderDetectPort {
    fun call(args: List<Json>): Observation {
        val fields = (args.getOrNull(0) as? Json.Obj)?.fields.orEmpty()
        val input = RenderInput(
            lang = fields["lang"].asText().orEmpty(),
            mime = fields["mime"].asText().orEmpty(),
            name = fields["name"].asText().orEmpty(),
            head = fields["head"].asText().orEmpty(),
        )
        return Observation.Ok(Json.Str(renderDetect(input).key))
    }
}
