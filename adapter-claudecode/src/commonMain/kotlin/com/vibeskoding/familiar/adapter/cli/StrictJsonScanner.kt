package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.adapter.cli.JsonTokens.INVALID

/**
 * Deepest nesting of arrays and objects that counts as JSON (corpus rule, FORMAT.md): 256 open containers parse, the
 * 257th makes the text invalid. Both runners apply it, so the answer does not depend on a library's own stack limit.
 */
internal const val MAX_JSON_DEPTH: Int = 256

/** What the scanner needs next. */
private enum class Expect { Value, ValueOrEnd, KeyOrEnd, Key, Colon, CommaOrEnd, Done }

/**
 * Decides whether [text] is one JSON document by RFC 8259 and nothing looser: no bare words (`abc`, `NaN`, `tru`), no
 * number outside the grammar (`01`, `0x10`, `1.`, `.5`, `+1`), no raw control character below U+0020 inside a string,
 * no comment, no single quote, no trailing comma, no byte order mark, no content after the value. Only the four JSON
 * white space characters (space, tab, CR, LF) separate tokens. Nesting deeper than [MAX_JSON_DEPTH] is invalid too.
 *
 * It exists because the JSON library's tree reader is looser than that grammar, and the corpus contract is that the
 * node and Kotlin runners both answer `invalid-json` for any text that is not JSON. It checks the grammar only and
 * builds no tree.
 *
 * One pass with no recursion, so any nesting depth is safe. Time O(n) for n = `text.length` (every character is read
 * once; the tokens are in [JsonTokens]); space O(d) for the nesting depth d, at most
 * [MAX_JSON_DEPTH].
 */
internal class StrictJsonScanner(private val text: String) {
    private var position = 0

    /** The `[` and `{` that are still open, innermost last. */
    private val open = ArrayDeque<Char>()

    /** True when the whole text is one valid JSON document. */
    fun isValid(): Boolean {
        var expect: Expect? = Expect.Value
        while (expect != null && expect != Expect.Done) expect = step(expect)
        return expect == Expect.Done
    }

    private fun step(expect: Expect): Expect? {
        skipWhitespace()
        val char = text.getOrNull(position)
        return when (expect) {
            Expect.Value -> startValue(char)
            Expect.ValueOrEnd -> if (char == ']') close('[') else startValue(char)
            Expect.KeyOrEnd -> if (char == '}') close('{') else startKey(char)
            Expect.Key -> startKey(char)
            Expect.Colon -> if (char == ':') advance(1, Expect.Value) else null
            Expect.CommaOrEnd -> afterValue(char)
            Expect.Done -> Expect.Done
        }
    }

    private fun startValue(char: Char?): Expect? = when (char) {
        '[' -> opening(char, Expect.ValueOrEnd)
        '{' -> opening(char, Expect.KeyOrEnd)
        '"' -> valueEndingAt(JsonTokens.stringEnd(text, position))
        't' -> valueEndingAt(JsonTokens.literalEnd(text, position, "true"))
        'f' -> valueEndingAt(JsonTokens.literalEnd(text, position, "false"))
        'n' -> valueEndingAt(JsonTokens.literalEnd(text, position, "null"))
        else -> if (char == '-' || char in '0'..'9') valueEndingAt(JsonTokens.numberEnd(text, position)) else null
    }

    private fun startKey(char: Char?): Expect? {
        val end = if (char == '"') JsonTokens.stringEnd(text, position) else INVALID
        return if (end == INVALID) null else advance(end - position, Expect.Colon)
    }

    private fun afterValue(char: Char?): Expect? = when (char) {
        ',' -> advance(1, if (open.last() == '[') Expect.Value else Expect.Key)
        ']' -> close('[')
        '}' -> close('{')
        else -> null
    }

    private fun advance(length: Int, next: Expect): Expect {
        position += length
        return next
    }

    private fun opening(bracket: Char, next: Expect): Expect? {
        if (open.size >= MAX_JSON_DEPTH) return null
        open.addLast(bracket)
        return advance(1, next)
    }

    private fun close(bracket: Char): Expect? {
        if (open.lastOrNull() != bracket) return null
        open.removeLast()
        position++
        return valueEnded()
    }

    private fun valueEndingAt(end: Int): Expect? {
        if (end == INVALID) return null
        position = end
        return valueEnded()
    }

    /** A value is complete: inside a container a comma or a closer must follow, at the top level only white space. */
    private fun valueEnded(): Expect? {
        if (open.isNotEmpty()) return Expect.CommaOrEnd
        skipWhitespace()
        return if (position == text.length) Expect.Done else null
    }

    private fun skipWhitespace() {
        while (position < text.length && text[position] in WHITESPACE) position++
    }

    private companion object {
        val WHITESPACE = charArrayOf(' ', '\t', '\r', '\n')
    }
}
