package com.vibeskoding.familiar.core.report.redact

/** Where a pattern was found. It is valid only until the search goes on. */
internal interface Found {
    val start: Int
    val end: Int

    /** The whole match. */
    val value: String

    /** The text of a group, or "" when the group took no part. */
    fun group(index: Int): String
}

/**
 * A compiled pattern. The platforms bring their own engine, because the common `Regex` hands the whole text to the
 * engine again for every match, which on Android copies it: quadratic on a long text with many matches.
 */
internal interface TextPattern {
    /** Every match from left to right, in one pass. */
    fun eachIn(text: String, action: (Found) -> Unit)

    fun isIn(text: String): Boolean

    /** A search of [text] that answers where the first match at or after a place starts, or -1. */
    fun startsIn(text: String): (from: Int) -> Int

    /** A search that reads one part after the other and looks only at the start of each. */
    fun atStarts(): (CharSequence) -> Found?
}

/** Compiles [source], written in the syntax that Java and ICU share. */
internal expect fun compilePattern(source: String, ignoreCase: Boolean = false): TextPattern

/** The Unicode normalisation form KC, in which a look-alike of a character is that character. */
internal expect fun nfkc(text: String): String
