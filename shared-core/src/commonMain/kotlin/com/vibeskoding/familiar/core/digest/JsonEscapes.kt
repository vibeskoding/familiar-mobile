package com.vibeskoding.familiar.core.digest

private const val HEX_DIGITS_IN_ESCAPE = 4
private const val UNICODE_ESCAPE_LENGTH = 6
private const val SIMPLE_ESCAPE_LENGTH = 2
private const val HEX_RADIX = 16
private const val HEX_LETTERS = 10

/** The character an escape stands for, and the number of characters of text it takes. */
public class JsonEscape internal constructor(public val char: Char, public val length: Int)

/**
 * The escapes of a JSON string: `\" \\ \/ \b \f \n \r \t` and `\uXXXX` with four hexadecimal digits (a lone surrogate
 * is kept).
 */
public object JsonEscapes {
    private val SIMPLE: Map<Char, Char> = mapOf(
        '"' to '"',
        '\\' to '\\',
        '/' to '/',
        'b' to '\b',
        'f' to '\u000c',
        'n' to '\n',
        'r' to '\r',
        't' to '\t',
    )

    /** The escape whose backslash is at [at] in [text], or `null` when it is not one JSON allows. O(1). */
    public fun decode(text: String, at: Int): JsonEscape? {
        val kind = text.getOrNull(at + 1)
        return when {
            kind == null -> null
            kind == 'u' -> hex4(text, at + 2)?.let { JsonEscape(it.toChar(), UNICODE_ESCAPE_LENGTH) }
            else -> SIMPLE[kind]?.let { JsonEscape(it, SIMPLE_ESCAPE_LENGTH) }
        }
    }

    private fun hex4(text: String, from: Int): Int? {
        val digits = (from until from + HEX_DIGITS_IN_ESCAPE).map { text.getOrNull(it)?.let(::hexValue) }
        return if (digits.any { it == null }) {
            null
        } else {
            digits.fold(0) { code, digit ->
                code * HEX_RADIX + (digit ?: 0)
            }
        }
    }

    private fun hexValue(char: Char): Int? = when (char) {
        in '0'..'9' -> char - '0'
        in 'a'..'f' -> char - 'a' + HEX_LETTERS
        in 'A'..'F' -> char - 'A' + HEX_LETTERS
        else -> null
    }
}
