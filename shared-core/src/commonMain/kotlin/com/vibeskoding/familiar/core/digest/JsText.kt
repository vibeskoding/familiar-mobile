package com.vibeskoding.familiar.core.digest

/**
 * White space as JavaScript's `\s` and `String.trim` define it, which the corpus uses (FORMAT.md, "Strings and
 * numbers"):
 * U+0009 to U+000D, space, U+00A0, U+1680, U+2000 to U+200A, U+2028, U+2029, U+202F, U+205F, U+3000 and U+FEFF. Not
 * Kotlin's `isWhitespace`: that one has U+001C to U+001F and U+0085 and lacks U+FEFF.
 */
internal fun Char.isJsSpace(): Boolean = when (this) {
    in '\t'..'\r', ' ', '\u00a0', '\u1680', in '\u2000'..'\u200a', '\u2028', '\u2029' -> true
    '\u202f', '\u205f', '\u3000', '\ufeff' -> true
    else -> false
}

/** True when the text has no character but [isJsSpace] ones (the empty text included). O(n). */
internal fun String.isBlankJs(): Boolean = all(Char::isJsSpace)

/** The text without [isJsSpace] characters at either end. O(n). */
internal fun String.trimJs(): String {
    var start = 0
    var end = length
    while (start < end && this[start].isJsSpace()) start++
    while (end > start && this[end - 1].isJsSpace()) end--
    return substring(start, end)
}

/** The index of the first character from [from] that is not [isJsSpace], or the length. O(run). */
internal fun String.skipJsSpace(from: Int = 0): Int {
    var at = from
    while (at < length && this[at].isJsSpace()) at++
    return at
}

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
