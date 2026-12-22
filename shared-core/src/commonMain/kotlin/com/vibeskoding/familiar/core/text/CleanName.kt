package com.vibeskoding.familiar.core.text

/** Longest cleaned name, in UTF-16 code units. */
public const val MAX_NAME_CHARS: Int = 200

private const val SPACE = ' '

/** Whitespace as JavaScript's `\s` defines it, which the VS Code sibling and the conformance corpus use. */
private val WHITESPACE_RANGES: List<CharRange> = listOf(
    '\t'..'\r',
    ' '..' ',
    '\u00a0'..'\u00a0',
    '\u1680'..'\u1680',
    '\u2000'..'\u200a',
    '\u2028'..'\u2029',
    '\u202f'..'\u202f',
    '\u205f'..'\u205f',
    '\u3000'..'\u3000',
    '\ufeff'..'\ufeff',
)

/**
 * Characters that draw nothing or change how the text around them is drawn: C0 and C1 controls, soft hyphen, Arabic
 * letter mark, zero-width space, left-to-right and right-to-left marks, bidi embeddings, overrides and isolates, word
 * joiner and invisible operators. Zero-width non-joiner and joiner stay: emoji sequences and Persian and Indic words
 * need them.
 */
private val INVISIBLE_RANGES: List<CharRange> = listOf(
    '\u0000'..'\u001f',
    '\u007f'..'\u009f',
    '\u00ad'..'\u00ad',
    '\u061c'..'\u061c',
    '\u200b'..'\u200b',
    '\u200e'..'\u200f',
    '\u202a'..'\u202e',
    '\u2060'..'\u2064',
    '\u2066'..'\u2069',
)

/** The tag characters U+E0000..U+E007F are the high surrogate U+DB40 followed by a low surrogate U+DC00..U+DC7F. */
private const val TAG_HIGH_SURROGATE = '\uDB40'
private val TAG_LOW_SURROGATES: CharRange = '\uDC00'..'\uDC7F'

private fun Char.inAny(ranges: List<CharRange>): Boolean = ranges.any { this in it }

private fun isTagCharacterAt(text: String, index: Int): Boolean =
    text[index] == TAG_HIGH_SURROGATE && index + 1 < text.length && text[index + 1] in TAG_LOW_SURROGATES

/** One line: whitespace runs collapsed to one space, invisible characters removed, no space at either end. */
private fun collapse(text: String): String {
    val line = StringBuilder(text.length)
    var index = 0
    while (index < text.length) {
        val char = text[index]
        when {
            char.inAny(WHITESPACE_RANGES) -> if (line.isNotEmpty() && line.last() != SPACE) line.append(SPACE)
            isTagCharacterAt(text, index) -> index++
            char.inAny(INVISIBLE_RANGES) -> Unit
            else -> line.append(char)
        }
        index++
    }
    if (line.isNotEmpty() && line.last() == SPACE) line.setLength(line.length - 1)
    return line.toString()
}

/**
 * A session name that is safe to show and to pass on a command line: one clean line of at most [MAX_NAME_CHARS] UTF-16
 * code units, never ending in half of a surrogate pair. `null` is the empty name.
 *
 * Time O(n) and space O(n), n = length of [name] in code units; the loop makes one pass and each character is tested
 * against a fixed list of 10 ranges.
 */
public fun cleanName(name: String?): String {
    val line = collapse(name.orEmpty())
    if (line.length <= MAX_NAME_CHARS) return line
    val cut = line.substring(0, MAX_NAME_CHARS)
    return (if (cut.last().isHighSurrogate()) cut.dropLast(1) else cut).trimEnd(SPACE)
}
