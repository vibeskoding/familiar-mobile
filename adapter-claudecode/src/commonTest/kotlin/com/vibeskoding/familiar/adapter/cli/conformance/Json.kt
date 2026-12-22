package com.vibeskoding.familiar.adapter.cli.conformance

/** A parsed JSON value. Equality is structural and ignores the key order of objects. */
internal sealed interface Json {
    data object Null : Json

    data class Bool(val value: Boolean) : Json

    /** Every JSON number as a double; the corpus holds integers below 2^53, which a double keeps exactly. */
    data class Num(val value: Double) : Json

    data class Str(val value: String) : Json

    data class Arr(val items: List<Json>) : Json

    data class Obj(val fields: Map<String, Json>) : Json
}

internal class JsonSyntaxException(message: String) : Exception(message)

/** The text of [value] when it is a string, else `null`. */
internal fun Json?.asText(): String? = (this as? Json.Str)?.value

/** The whole number of [value] when it is an integral number, else `null`. */
internal fun Json?.asWholeNumber(): Long? = (this as? Json.Num)?.value?.takeIf { it % 1.0 == 0.0 }?.toLong()

/**
 * A strict JSON reader (RFC 8259) for the corpus files: no comments, no trailing commas, no unescaped control
 * characters, no content after the value. Test-only; the corpus is trusted data, so it is small and not hardened
 * beyond a nesting limit. Time and space O(n) for n characters.
 */
internal class JsonReader private constructor(private val text: String) {
    private var position = 0

    private fun fail(message: String): Nothing = throw JsonSyntaxException("$message at offset $position")

    private fun peek(): Char? = text.getOrNull(position)

    private fun skipSpace() {
        while (peek() in SPACE) position++
    }

    private fun expect(char: Char) {
        if (peek() != char) fail("expected '$char'")
        position++
    }

    private fun readDocument(): Json {
        skipSpace()
        val value = readValue(depth = 0)
        skipSpace()
        if (position != text.length) fail("unexpected content after the value")
        return value
    }

    private fun readValue(depth: Int): Json {
        if (depth > MAX_DEPTH) fail("nesting deeper than $MAX_DEPTH")
        return when (val char = peek()) {
            '{' -> readObject(depth)
            '[' -> readArray(depth)
            '"' -> Json.Str(readString())
            't' -> readLiteral("true", Json.Bool(true))
            'f' -> readLiteral("false", Json.Bool(false))
            'n' -> readLiteral("null", Json.Null)
            else -> if (char == '-' || char in '0'..'9') readNumber() else fail("unexpected character")
        }
    }

    private fun readLiteral(word: String, value: Json): Json {
        if (!text.startsWith(word, position)) fail("expected $word")
        position += word.length
        return value
    }

    private fun readObject(depth: Int): Json {
        expect('{')
        val fields = LinkedHashMap<String, Json>()
        skipSpace()
        if (peek() == '}') {
            position++
            return Json.Obj(fields)
        }
        do {
            skipSpace()
            val key = readString()
            skipSpace()
            expect(':')
            skipSpace()
            fields[key] = readValue(depth + 1)
            skipSpace()
        } while (nextMember('}'))
        return Json.Obj(fields)
    }

    private fun readArray(depth: Int): Json {
        expect('[')
        val items = ArrayList<Json>()
        skipSpace()
        if (peek() == ']') {
            position++
            return Json.Arr(items)
        }
        do {
            skipSpace()
            items += readValue(depth + 1)
            skipSpace()
        } while (nextMember(']'))
        return Json.Arr(items)
    }

    /** After a member: true when a comma announces another one, false after the closing [close]. */
    private fun nextMember(close: Char): Boolean {
        val char = peek()
        position++
        return when (char) {
            ',' -> true
            close -> false
            else -> fail("expected ',' or '$close'")
        }
    }

    private fun readString(): String {
        expect('"')
        val out = StringBuilder()
        while (true) {
            val char = peek() ?: fail("unterminated string")
            position++
            when {
                char == '"' -> return out.toString()
                char == '\\' -> out.append(readEscape())
                char < ' ' -> fail("unescaped control character")
                else -> out.append(char)
            }
        }
    }

    private fun readEscape(): Char {
        val code = peek() ?: fail("unterminated escape")
        position++
        return when (code) {
            'u' -> readUnicodeEscape()
            else -> SIMPLE_ESCAPES[code] ?: fail("bad escape '\\$code'")
        }
    }

    private fun readUnicodeEscape(): Char {
        val digits = text.substring(position, minOf(position + HEX_DIGITS, text.length))
        if (digits.length != HEX_DIGITS || !digits.all { it.isAsciiHex() }) fail("bad \\u escape")
        position += HEX_DIGITS
        return digits.toInt(HEX_RADIX).toChar()
    }

    private fun readNumber(): Json {
        val start = position
        if (peek() == '-') position++
        if (peek() == '0') position++ else readDigits()
        if (peek() == '.') {
            position++
            readDigits()
        }
        if (peek() == 'e' || peek() == 'E') {
            position++
            if (peek() == '+' || peek() == '-') position++
            readDigits()
        }
        return Json.Num(text.substring(start, position).toDouble())
    }

    private fun readDigits() {
        val start = position
        while (peek() in '0'..'9') position++
        if (position == start) fail("expected a digit")
    }

    private fun Char.isAsciiHex(): Boolean = this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'

    companion object {
        private const val MAX_DEPTH = 100
        private const val HEX_DIGITS = 4
        private const val HEX_RADIX = 16
        private val SPACE = setOf(' ', '\t', '\n', '\r')
        private val SIMPLE_ESCAPES = mapOf(
            '"' to '"',
            '\\' to '\\',
            '/' to '/',
            'b' to '\b',
            'f' to '\u000c',
            'n' to '\n',
            'r' to '\r',
            't' to '\t',
        )

        /** Parses [text] as one JSON document; throws [JsonSyntaxException] on any deviation from the grammar. */
        fun parse(text: String): Json = JsonReader(text).readDocument()
    }
}
