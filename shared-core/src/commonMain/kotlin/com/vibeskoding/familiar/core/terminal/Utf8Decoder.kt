package com.vibeskoding.familiar.core.terminal

internal const val REPLACEMENT_CHARACTER: Int = 0xFFFD
private const val ASCII_END = 0x80
private const val CONTINUATION_BITS = 6
private const val CONTINUATION_MASK = 0x3F
private const val CONTINUATION_FIRST = 0x80
private const val CONTINUATION_LAST = 0xBF
private const val TWO_BYTE_FIRST = 0xC2
private const val TWO_BYTE_LAST = 0xDF
private const val TWO_BYTE_MASK = 0x1F
private const val THREE_BYTE_LAST = 0xEF
private const val THREE_BYTE_MASK = 0x0F
private const val FOUR_BYTE_LAST = 0xF4
private const val FOUR_BYTE_MASK = 0x07
private const val THREE_BYTE_MINIMUM = 0x800
private const val FOUR_BYTE_MINIMUM = 0x10000
private const val LAST_CODE_POINT = 0x10FFFF
private const val SURROGATE_FIRST = 0xD800
private const val SURROGATE_LAST = 0xDFFF
private const val THREE_BYTE_REST = 2
private const val FOUR_BYTE_REST = 3

/**
 * Decodes UTF-8 one byte at a time, so a character may be split between two chunks. A broken sequence gives one
 * U+FFFD and the byte that broke it is read again, so it can never hide an escape character. O(1) per byte.
 */
internal class Utf8Decoder(private val emit: (Int) -> Unit) {
    private var rest = 0
    private var value = 0
    private var minimum = 0

    /** True while a character is not complete. */
    val isInside: Boolean get() = rest > 0

    fun feed(byte: Int) {
        if (rest > 0) {
            if (byte in CONTINUATION_FIRST..CONTINUATION_LAST) return continueWith(byte)
            abort()
        }
        begin(byte)
    }

    /** Ends a character that will not be completed. */
    fun abort() {
        if (rest == 0) return
        rest = 0
        emit(REPLACEMENT_CHARACTER)
    }

    private fun begin(byte: Int) = when (byte) {
        in 0 until ASCII_END -> emit(byte)

        in TWO_BYTE_FIRST..TWO_BYTE_LAST -> expect(1, byte and TWO_BYTE_MASK, ASCII_END)

        in (TWO_BYTE_LAST + 1)..THREE_BYTE_LAST ->
            expect(THREE_BYTE_REST, byte and THREE_BYTE_MASK, THREE_BYTE_MINIMUM)

        in (THREE_BYTE_LAST + 1)..FOUR_BYTE_LAST ->
            expect(FOUR_BYTE_REST, byte and FOUR_BYTE_MASK, FOUR_BYTE_MINIMUM)

        else -> emit(REPLACEMENT_CHARACTER)
    }

    private fun expect(count: Int, bits: Int, least: Int) {
        rest = count
        value = bits
        minimum = least
    }

    private fun continueWith(byte: Int) {
        value = (value shl CONTINUATION_BITS) or (byte and CONTINUATION_MASK)
        rest -= 1
        if (rest > 0) return
        val valid = value in minimum..LAST_CODE_POINT && value !in SURROGATE_FIRST..SURROGATE_LAST
        emit(if (valid) value else REPLACEMENT_CHARACTER)
    }
}
