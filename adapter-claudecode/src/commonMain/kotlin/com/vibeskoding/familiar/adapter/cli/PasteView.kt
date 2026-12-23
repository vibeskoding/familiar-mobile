package com.vibeskoding.familiar.adapter.cli

// What the bubble hides from a prompt's text. One forward or backward scan each: a pattern anchored at the end of the
// text would be quadratic on a long run of blank lines.

private val PASTE_TAGS = listOf("<pasted_content id=\"", "</pasted_content id=\"")
private const val PASTE_TAG_END = "\">"
private const val MAX_PASTE_ID_CHARS = 16
private const val LINE_ENDS = "\n\r\u2028\u2029"

/**
 * [text] as the bubble shows it: the two lines the program puts around a long paste are emptied wherever they stand,
 * then the blank lines at both ends go; indentation stays. Time and space O(n).
 */
internal fun viewText(text: String): String = trimBlankLines(withoutPasteTags(text))

private fun withoutPasteTags(text: String): String {
    val out = StringBuilder(text.length)
    var start = 0
    while (start <= text.length) {
        var end = start
        while (end < text.length && text[end] !in LINE_ENDS) end++
        val line = text.substring(start, end)
        if (!isPasteTagLine(line)) out.append(line)
        if (end < text.length) out.append(text[end])
        start = end + 1
    }
    return out.toString()
}

private fun isPasteTagLine(line: String): Boolean {
    val tagged = line.trim { it == ' ' || it == '\t' }
    val id = PASTE_TAGS.firstOrNull { tagged.startsWith(it) }
        ?.takeIf { tagged.endsWith(PASTE_TAG_END) }
        ?.takeIf { tagged.length > it.length + PASTE_TAG_END.length }
        ?.let { tagged.substring(it.length, tagged.length - PASTE_TAG_END.length) }
    return id != null && id.length <= MAX_PASTE_ID_CHARS &&
        id.all { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' }
}

private fun trimBlankLines(text: String): String {
    val start = leadingBlankEnd(text)
    var end = text.length
    var at = end
    while (at > start) {
        while (at > start && (text[at - 1] == ' ' || text[at - 1] == '\t')) at--
        if (at <= start || text[at - 1] != '\n') break
        at--
        if (at > start && text[at - 1] == '\r') at--
        end = at
    }
    return text.substring(start, end)
}

/** Where the first line with more than spaces and tabs starts; a line ends at `\n` or `\r\n`. */
private fun leadingBlankEnd(text: String): Int {
    var start = 0
    var at = 0
    while (at < text.length && text[at] in " \t\r\n") {
        val lone = text[at] == '\r' && text.getOrNull(at + 1) != '\n'
        if (lone) break
        if (text[at] == '\n') start = at + 1
        at++
    }
    return start
}
