package com.vibeskoding.familiar.adapter.cli

/**
 * The JSON tokens other than structure, as pure functions of the text and a start index: each returns the index
 * just after the token, or [INVALID] when the text at that index is not a token of that kind. Every character is read
 * at most once: time O(length of the token), space O(1).
 */
internal object JsonTokens {
    /** Returned when no token of the asked kind starts at the index. */
    const val INVALID: Int = -1

    private const val FIRST_PRINTABLE = ' '
    private const val SIMPLE_ESCAPE_LENGTH = 2
    private const val UNICODE_DIGITS = 4
    private const val UNICODE_ESCAPE_LENGTH = 6
    private const val EXPONENT_MARKS = "eE"
    private const val SIGNS = "+-"
    private const val NON_ZERO_DIGITS = "123456789"
    private val SIMPLE_ESCAPES = charArrayOf('"', '\\', '/', 'b', 'f', 'n', 'r', 't')
    private val DIGITS = '0'..'9'
    private val HEX_DIGITS: CharArray = (('0'..'9') + ('a'..'f') + ('A'..'F')).toCharArray()

    /** End of [word] (`true`, `false` or `null`) when the text has it at [from], else [INVALID]. */
    fun literalEnd(text: String, from: Int, word: String): Int =
        if (text.startsWith(word, from)) from + word.length else INVALID

    /**
     * End of the string that opens with the quote at [from]. Raw control characters below U+0020, an escape other than
     * `\" \\ \/ \b \f \n \r \t` and `\uXXXX` (four hex digits), and a missing closing quote make it [INVALID].
     */
    fun stringEnd(text: String, from: Int): Int {
        var index = from + 1
        var unit = 1
        while (unit > 0 && index < text.length && text[index] != '"') {
            unit = unitLength(text, index)
            index += unit
        }
        return if (unit > 0 && index < text.length) index + 1 else INVALID
    }

    /** Characters taken by the string unit at [index]: 1 for a plain one, 2 or 6 for an escape, 0 when invalid. */
    private fun unitLength(text: String, index: Int): Int {
        val char = text[index]
        return when {
            char < FIRST_PRINTABLE -> 0
            char != '\\' -> 1
            else -> escapeLength(text, index)
        }
    }

    private fun escapeLength(text: String, backslash: Int): Int {
        val escape = text.getOrNull(backslash + 1) ?: return 0
        return when {
            escape == 'u' -> if (hasHexDigits(text, backslash + 2, UNICODE_DIGITS)) UNICODE_ESCAPE_LENGTH else 0
            escape in SIMPLE_ESCAPES -> SIMPLE_ESCAPE_LENGTH
            else -> 0
        }
    }

    private fun hasHexDigits(text: String, from: Int, count: Int): Boolean =
        from + count <= text.length && (from until from + count).all { text[it] in HEX_DIGITS }

    /** End of the number at [from]: `-? (0 | [1-9][0-9]*) (. [0-9]+)? ([eE] [+-]? [0-9]+)?`, else [INVALID]. */
    fun numberEnd(text: String, from: Int): Int {
        val unsigned = if (text.getOrNull(from) == '-') from + 1 else from
        return exponentEnd(text, fractionEnd(text, integerEnd(text, unsigned)))
    }

    private fun integerEnd(text: String, from: Int): Int = when {
        text.getOrNull(from) == '0' -> from + 1
        text.getOrNull(from).isOneOf(NON_ZERO_DIGITS) -> digitsEnd(text, from)
        else -> INVALID
    }

    private fun fractionEnd(text: String, from: Int): Int = when {
        from == INVALID -> INVALID
        text.getOrNull(from) != '.' -> from
        else -> digitsEnd(text, from + 1)
    }

    private fun exponentEnd(text: String, from: Int): Int = when {
        from == INVALID -> INVALID
        !text.getOrNull(from).isOneOf(EXPONENT_MARKS) -> from
        text.getOrNull(from + 1).isOneOf(SIGNS) -> digitsEnd(text, from + 2)
        else -> digitsEnd(text, from + 1)
    }

    /** End of one or more ASCII digits that start at [from], else [INVALID]. */
    private fun digitsEnd(text: String, from: Int): Int {
        var index = from
        while (index < text.length && text[index] in DIGITS) index++
        return if (index > from) index else INVALID
    }

    private fun Char?.isOneOf(chars: String): Boolean = this != null && this in chars
}
