package com.vibeskoding.familiar.core.files

private const val HEX_RADIX = 16
private const val HEX_DIGITS = 4

/** Zero-width characters and marks that turn the reading direction: they can make a name look like another one. */
private val INVISIBLE = listOf('\u200B'..'\u200F', '\u2028'..'\u202E', '\u2060'..'\u2069', '\uFEFF'..'\uFEFF')

private fun Char.isHidden(): Boolean = isISOControl() || INVISIBLE.any { this in it }

/**
 * [text] with every control, zero-width and direction character written out, such as `<U+202E>`, so that a name from
 * the computer cannot pretend to be another one. Never use the result as a path. O(n).
 */
public fun visibleText(text: String): String = if (text.none { it.isHidden() }) {
    text
} else {
    buildString {
        for (char in text) {
            if (char.isHidden()) {
                append("<U+").append(char.code.toString(HEX_RADIX).uppercase().padStart(HEX_DIGITS, '0')).append('>')
            } else {
                append(char)
            }
        }
    }
}

/** Units of a file size, each 1,024 times the one before. */
public enum class SizeUnit { Bytes, KiB, MiB, GiB, TiB }

/** A size to show: [tenths] of a [unit], so that no rounding hides that a file is over a limit by a byte. */
public data class ShownSize(val tenths: Long, val unit: SizeUnit)

private const val UNIT_STEP = 1024L
private const val TENTHS = 10L

/** [bytes] in the largest unit that gives at least 1, rounded down to a tenth. O(1). */
public fun shownSize(bytes: Long): ShownSize {
    var divisor = 1L
    var unit = 0
    while (unit < SizeUnit.entries.lastIndex && bytes / divisor >= UNIT_STEP) {
        divisor *= UNIT_STEP
        unit++
    }
    val whole = bytes / divisor
    // Dividing before multiplying keeps the number inside a Long for the largest sizes.
    val rest = if (unit == 0) 0L else bytes % divisor / (divisor / UNIT_STEP) * TENTHS / UNIT_STEP
    return ShownSize(whole * TENTHS + rest, SizeUnit.entries[unit])
}
