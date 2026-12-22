package com.vibeskoding.familiar.core.cache

private const val MAX_FRACTION_DIGITS = 9
private const val MS_DIGITS = 3
private const val DECIMAL = 10
private val DIGIT_VALUES = 0..9

/** A cursor over the text. Any mismatch makes [atEnd] false for good, so the caller checks once at the end. */
internal class IsoReader(private val text: String) {
    private var position = 0
    private var failed = false

    fun digits(count: Int): Int {
        var value = 0
        repeat(count) { _ ->
            val digit = text.getOrNull(position)?.let { it - '0' }
            if (digit == null || digit !in DIGIT_VALUES) failed = true else value = value * DECIMAL + digit
            position++
        }
        return value
    }

    fun after(separator: Char): IsoReader {
        if (text.getOrNull(position) != separator) failed = true
        position++
        return this
    }

    /** An optional `.` and 1 to 9 digits, as milliseconds (the first three digits, padded with zeros). */
    fun fractionMillis(): Int {
        if (text.getOrNull(position) != '.') return 0
        position++
        val start = position
        var millis = 0
        while (text.getOrNull(position)?.let { it - '0' in DIGIT_VALUES } == true) {
            if (position - start < MS_DIGITS) millis = millis * DECIMAL + (text[position] - '0')
            position++
        }
        val count = position - start
        if (count !in 1..MAX_FRACTION_DIGITS) failed = true
        repeat(MS_DIGITS - count) { millis *= DECIMAL }
        return millis
    }

    fun atEnd(): Boolean = !failed && position == text.length
}
