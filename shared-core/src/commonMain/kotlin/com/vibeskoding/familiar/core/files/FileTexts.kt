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
