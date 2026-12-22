package com.vibeskoding.familiar.core.digest

/** The JSON a digest block is read from; an object keeps its members in order and has no repeated name. */
internal sealed interface DigestJson {
    data object Null : DigestJson

    data class Bool(val value: Boolean) : DigestJson

    /** Every JSON number is a double, as in JavaScript, so an integer above 2^53 is rounded before it is judged. */
    data class Num(val value: Double) : DigestJson

    data class Text(val value: String) : DigestJson

    data class Arr(val items: List<DigestJson>) : DigestJson

    data class Obj(val members: Map<String, DigestJson>) : DigestJson
}
