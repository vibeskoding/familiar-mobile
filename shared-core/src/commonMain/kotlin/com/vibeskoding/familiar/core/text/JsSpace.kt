package com.vibeskoding.familiar.core.text

/**
 * White space as JavaScript's `\s` and `String.trim` define it, which the corpus uses (FORMAT.md, "Strings and
 * numbers"):
 * U+0009 to U+000D, space, U+00A0, U+1680, U+2000 to U+200A, U+2028, U+2029, U+202F, U+205F, U+3000 and U+FEFF. Not
 * Kotlin's `isWhitespace`: that one has U+001C to U+001F and U+0085 and lacks U+FEFF.
 */
public fun Char.isJsSpace(): Boolean = when (this) {
    in '\t'..'\r', ' ', '\u00a0', '\u1680', in '\u2000'..'\u200a', '\u2028', '\u2029' -> true
    '\u202f', '\u205f', '\u3000', '\ufeff' -> true
    else -> false
}

/** True when the text has no character but [isJsSpace] ones (the empty text included). O(n). */
public fun String.isBlankJs(): Boolean = all(Char::isJsSpace)

/** The text without [isJsSpace] characters at either end. O(n). */
public fun String.trimJs(): String {
    var start = 0
    var end = length
    while (start < end && this[start].isJsSpace()) start++
    while (end > start && this[end - 1].isJsSpace()) end--
    return substring(start, end)
}

/** The index of the first character from [from] that is not [isJsSpace], or the length. O(run). */
public fun String.skipJsSpace(from: Int = 0): Int {
    var at = from
    while (at < length && this[at].isJsSpace()) at++
    return at
}

/** The text without [isJsSpace] characters at its end. O(n). */
public fun String.trimEndJs(): String {
    var end = length
    while (end > 0 && this[end - 1].isJsSpace()) end--
    return substring(0, end)
}
