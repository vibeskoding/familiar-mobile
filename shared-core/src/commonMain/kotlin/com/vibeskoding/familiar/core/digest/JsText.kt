package com.vibeskoding.familiar.core.digest

private const val SUPPLEMENTARY_BASE = 0x10000
private const val SURROGATE_SHIFT = 10
private const val SURROGATE_FIRST = 0xd800
private const val SURROGATE_LAST = 0xdfff
private const val SURROGATE_PAIR_WIDTH = 2

/** The code point at [index]: a high surrogate followed by a low one is one code point, a lone surrogate is itself. */
internal fun String.codePointAtUnit(index: Int): Int {
    val high = this[index]
    val low = getOrNull(index + 1)
    return if (high.isHighSurrogate() && low != null && low.isLowSurrogate()) {
        SUPPLEMENTARY_BASE + ((high.code - SURROGATE_FIRST) shl SURROGATE_SHIFT) + (low.code - LOW_SURROGATE_FIRST)
    } else {
        high.code
    }
}

private const val LOW_SURROGATE_FIRST = 0xdc00

/** UTF-16 units that [codePoint] takes. */
internal fun unitsOf(codePoint: Int): Int = if (codePoint >= SUPPLEMENTARY_BASE) SURROGATE_PAIR_WIDTH else 1

/** True for a code point that is a surrogate on its own (a pair is read as one code point, so this is a lone one). */
internal fun isLoneSurrogate(codePoint: Int): Boolean = codePoint in SURROGATE_FIRST..SURROGATE_LAST

/** The code point that ends just before [index] (a pair counts as one), or `null` at the start. */
internal fun String.codePointBeforeUnit(index: Int): Int? {
    val last = getOrNull(index - 1)
    val first = getOrNull(index - SURROGATE_PAIR_WIDTH)
    return when {
        last == null -> null

        last.isLowSurrogate() && first != null && first.isHighSurrogate() -> codePointAtUnit(
            index - SURROGATE_PAIR_WIDTH,
        )

        else -> last.code
    }
}
