package com.vibeskoding.familiar.core.digest

private const val JSON_SPACE = " \t\n\r"

/** Thrown by a [JsonCursor] when the text is not accepted; never leaves [DigestJsonReader.read]. */
internal class JsonRejected : Exception()

/**
 * The tokens of a JSON text, read from a position that only moves forward: strings with their escapes, numbers by the
 * RFC 8259 grammar, the words `true`, `false` and `null`, and the four JSON white-space characters. Anything else is
 * refused with [JsonRejected]. Every character is read once: time O(length of the token), space O(1) beyond the token.
 */
internal class JsonCursor(private val text: String) {
    var at = 0
        private set

    fun fail(): Nothing = throw JsonRejected()

    /** The character of the escape at the cursor (a backslash), moving past it. */
    private fun escaped(): Char {
        val escape = JsonEscapes.decode(text, at) ?: fail()
        at += escape.length
        return escape.char
    }

    fun peek(): Char? = text.getOrNull(at)

    fun atEnd(): Boolean = at == text.length

    fun skip() {
        at++
    }

    fun skipSpace() {
        while (peek().let { it != null && it in JSON_SPACE }) at++
    }

    fun literal(word: String) {
        if (!text.startsWith(word, at)) fail()
        at += word.length
    }

    /**
     * The string that opens with the quote at the cursor; a raw control character and an unknown escape are refused.
     */
    fun string(): String {
        at++
        val out = StringBuilder()
        var closed = false
        while (!closed) {
            val char = peek() ?: fail()
            when {
                char == '"' -> {
                    at++
                    closed = true
                }

                char < ' ' -> fail()

                char == '\\' -> out.append(escaped())

                else -> {
                    out.append(char)
                    at++
                }
            }
        }
        return out.toString()
    }

    /** `-? (0 | [1-9][0-9]*) (. [0-9]+)? ([eE] [+-]? [0-9]+)?` as a double. */
    fun number(): Double {
        val start = at
        if (peek() == '-') at++
        when (peek()) {
            '0' -> at++
            in '1'..'9' -> skipDigits()
            else -> fail()
        }
        if (peek() == '.') {
            at++
            requireDigits()
        }
        if (peek() == 'e' || peek() == 'E') {
            at++
            if (peek() == '+' || peek() == '-') at++
            requireDigits()
        }
        return text.substring(start, at).toDouble()
    }

    private fun skipDigits() {
        while (peek() in '0'..'9') at++
    }

    private fun requireDigits() {
        if (peek() !in '0'..'9') fail()
        skipDigits()
    }
}
