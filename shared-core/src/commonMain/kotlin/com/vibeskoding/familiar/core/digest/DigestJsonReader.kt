package com.vibeskoding.familiar.core.digest

/**
 * The deepest nesting of arrays and objects that is read; the top-level value is level 1. A technical safeguard of the
 * corpus (FORMAT.md, "Digest"), not a product limit: a text nested deeper is simply not a digest.
 */
internal const val MAX_DIGEST_JSON_DEPTH: Int = 256

/**
 * Reads text as one JSON document by RFC 8259 and the two rules the corpus adds: an object with the same member name
 * twice is not accepted (names are compared after unescaping), and nesting beyond [MAX_DIGEST_JSON_DEPTH] is not
 * accepted. Only space, tab, CR and LF are white space; a byte order mark, a comment, a trailing comma, a bare word
 * and a raw control character in a string are all refused. A lone surrogate written as an escape is kept.
 *
 * Time O(n) for n = text length; space O(depth) for the recursion plus the value built. The recursion is at most
 * [MAX_DIGEST_JSON_DEPTH] deep, so no input can overflow the stack.
 */
internal class DigestJsonReader private constructor(text: String) {
    private val cursor = JsonCursor(text)

    private fun document(): DigestJson {
        val value = value(depth = 0)
        cursor.skipSpace()
        if (!cursor.atEnd()) cursor.fail()
        return value
    }

    private fun value(depth: Int): DigestJson {
        cursor.skipSpace()
        return when (cursor.peek()) {
            '[' -> array(opened(depth))
            '{' -> obj(opened(depth))
            '"' -> DigestJson.Text(cursor.string())
            't' -> word("true", DigestJson.Bool(true))
            'f' -> word("false", DigestJson.Bool(false))
            'n' -> word("null", DigestJson.Null)
            else -> DigestJson.Num(cursor.number())
        }
    }

    private fun word(word: String, value: DigestJson): DigestJson {
        cursor.literal(word)
        return value
    }

    /** The depth inside the container that starts at the cursor. */
    private fun opened(depth: Int): Int {
        if (depth + 1 > MAX_DIGEST_JSON_DEPTH) cursor.fail()
        return depth + 1
    }

    private fun array(depth: Int): DigestJson {
        cursor.skip()
        val items = ArrayList<DigestJson>()
        cursor.skipSpace()
        if (cursor.peek() == ']') {
            cursor.skip()
        } else {
            do {
                items.add(value(depth))
                cursor.skipSpace()
            } while (separated(']'))
        }
        return DigestJson.Arr(items)
    }

    private fun obj(depth: Int): DigestJson {
        cursor.skip()
        val members = LinkedHashMap<String, DigestJson>()
        cursor.skipSpace()
        if (cursor.peek() == '}') {
            cursor.skip()
        } else {
            do {
                if (members.put(name(), value(depth)) != null) cursor.fail()
                cursor.skipSpace()
            } while (separated('}'))
        }
        return DigestJson.Obj(members)
    }

    /** The member name and its colon. */
    private fun name(): String {
        cursor.skipSpace()
        if (cursor.peek() != '"') cursor.fail()
        val name = cursor.string()
        cursor.skipSpace()
        if (cursor.peek() != ':') cursor.fail()
        cursor.skip()
        return name
    }

    /**
     * After a member or an item: true after a comma (another one follows), false after [closer]; anything else is
     * refused.
     */
    private fun separated(closer: Char): Boolean {
        val char = cursor.peek()
        if (char != ',' && char != closer) cursor.fail()
        cursor.skip()
        return char == ','
    }

    companion object {
        /**
         * The document, or `null` when the text is not accepted. Never throws.
         */
        // reason: JsonRejected only carries "not accepted" out of the recursion; the caller gets null, there is no
        // cause to keep
        @Suppress("SwallowedException")
        fun read(text: String): DigestJson? = try {
            DigestJsonReader(text).document()
        } catch (_: JsonRejected) {
            null
        }
    }
}
