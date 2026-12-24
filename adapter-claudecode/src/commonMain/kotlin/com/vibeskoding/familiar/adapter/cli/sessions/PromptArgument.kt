package com.vibeskoding.familiar.adapter.cli.sessions

/**
 * The most bytes a prompt may take inside a script, with every quote counted as the shell writes it. Linux refuses one
 * argument above 128 KiB, and the wrapper passes the whole script as one; the rest of the script needs far less than
 * the difference.
 */
internal const val PROMPT_BYTES: Int = 98_304

private const val ONE_BYTE = 0x80
private const val TWO_BYTES = 0x800

/** UTF-8 needs this many for one `Char`; a pair of them takes four. */
private const val MOST_BYTES_OF_A_CHAR = 3

/** A quote inside a quoted word is written as four characters. */
private const val QUOTE_BYTES = 4

private const val PAIR_BYTES = 4

/** A prompt in two parts; [rest] is empty when all of it fits in one argument. */
internal data class SplitPrompt(val first: String, val rest: String)

/**
 * [prompt] cut where its quoted form reaches [limit] bytes, never inside a character. Both parts together are the
 * prompt, unchanged. O(n) time, and it copies only when it has to cut.
 */
internal fun splitPrompt(prompt: String, limit: Int = PROMPT_BYTES): SplitPrompt {
    var bytes = 0
    var index = 0
    while (index < prompt.length) {
        val width = if (prompt.isPairAt(index)) 2 else 1
        bytes += if (width == 2) PAIR_BYTES else quotedBytesOf(prompt[index])
        if (bytes > limit) return SplitPrompt(prompt.substring(0, index), prompt.substring(index))
        index += width
    }
    return SplitPrompt(prompt, "")
}

private fun String.isPairAt(index: Int): Boolean =
    this[index].isHighSurrogate() && index + 1 < length && this[index + 1].isLowSurrogate()

private fun quotedBytesOf(char: Char): Int = when {
    char == '\'' -> QUOTE_BYTES
    char.code < ONE_BYTE -> 1
    char.code < TWO_BYTES -> 2
    else -> MOST_BYTES_OF_A_CHAR
}
