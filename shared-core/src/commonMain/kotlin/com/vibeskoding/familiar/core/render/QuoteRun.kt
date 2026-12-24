package com.vibeskoding.familiar.core.render

private const val QUOTE_MARK = '>'

/** Lines of a message that follow one another and are all quoted, or all not. */
public data class QuoteRun(val isQuoted: Boolean, val text: String)

/**
 * [text] as a person typed it, cut into the lines that start with `>` and the others (US-204.3). A quoted line comes
 * without its mark and one space. O(length).
 */
public fun quoteRuns(text: String): List<QuoteRun> {
    val runs = mutableListOf<QuoteRun>()
    val lines = mutableListOf<String>()
    var isQuoted = false
    fun close() {
        if (lines.isNotEmpty()) runs += QuoteRun(isQuoted, lines.joinToString("\n"))
        lines.clear()
    }
    for (line in text.split('\n')) {
        val quoted = line.startsWith(QUOTE_MARK)
        if (quoted != isQuoted) close()
        isQuoted = quoted
        lines += if (quoted) line.substring(1).removePrefix(" ") else line
    }
    close()
    return runs
}
