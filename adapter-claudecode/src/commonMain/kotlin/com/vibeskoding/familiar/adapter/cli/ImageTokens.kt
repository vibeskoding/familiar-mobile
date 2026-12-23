package com.vibeskoding.familiar.adapter.cli

private const val TOKEN_OPEN = "[Image #"

/** The largest whole number that JavaScript counts exactly, so both apps renumber the same tokens. */
private const val MAX_EXACT_NUMBER = 9_007_199_254_740_991L

/**
 * [line] with every `[Image #N]` raised by [before]. A number that cannot be counted exactly is left as written.
 * O(n).
 */
internal fun countTokensOn(line: String, before: Int): String {
    val out = StringBuilder()
    var copied = 0
    var at = line.indexOf(TOKEN_OPEN)
    while (at >= 0) {
        val digits = at + TOKEN_OPEN.length
        var end = digits
        while (end < line.length && line[end] in '0'..'9') end++
        val number = line.substring(digits, end).toLongOrNull()?.takeIf { it <= MAX_EXACT_NUMBER - before }
        if (number != null && line.getOrNull(end) == ']') {
            out.append(line, copied, digits).append(number + before)
            copied = end
        }
        at = line.indexOf(TOKEN_OPEN, at + 1)
    }
    return out.append(line, copied, line.length).toString()
}
