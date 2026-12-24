package com.vibeskoding.familiar.core.render

/** The text of one line of the HTML of a copy: its spans as tags, and everything else escaped. */
private const val CODE_MARK_STYLE = "font-family: monospace"

private val WEB_OR_MAIL = Regex("""(?i)(?:https?://|mailto:)[^\s\p{Z}]+""")

/** The tags of one span, or none for a span that only the screen knows, or for a link that leads elsewhere. */
private fun tagsOf(style: InlineStyle): Pair<String, String>? = when (style) {
    InlineStyle.Bold -> "<strong>" to "</strong>"

    InlineStyle.Italic -> "<em>" to "</em>"

    InlineStyle.Strike -> "<del>" to "</del>"

    InlineStyle.Code -> "<code style=\"$CODE_MARK_STYLE\">" to "</code>"

    InlineStyle.Hidden, is InlineStyle.Path -> null

    is InlineStyle.Link ->
        style.target
            .takeIf { WEB_OR_MAIL.matches(it) && visibleText(it).marks.isEmpty() }
            ?.let { "<a href=\"${escaped(it)}\">" to "</a>" }
}

private class OpenTag(val end: Int, val close: String)

/** [line] with its spans as tags that lie within each other; a span that crosses another is closed with it. */
internal fun StringBuilder.appendLine(line: RichLine) {
    val spans = line.spans
        .filter { it.start in 0 until it.end && it.end <= line.text.length }
        .sortedWith(compareBy<InlineSpan> { it.start }.thenByDescending { it.end })
    val open = ArrayDeque<OpenTag>()
    var written = 0
    fun writeTo(end: Int) {
        appendText(line.text, written, end)
        written = end
    }
    fun closeUpTo(place: Int) {
        while (open.lastOrNull()?.let { it.end <= place } == true) {
            val last = open.removeLast()
            writeTo(last.end)
            append(last.close)
        }
    }
    for (span in spans) {
        closeUpTo(span.start)
        val tags = tagsOf(span.style) ?: continue
        writeTo(span.start)
        append(tags.first)
        open.addLast(OpenTag(minOf(span.end, open.lastOrNull()?.end ?: span.end), tags.second))
    }
    closeUpTo(line.text.length)
    writeTo(line.text.length)
}

private fun StringBuilder.appendText(text: String, from: Int, to: Int) {
    for (index in from until to) {
        if (text[index] == '\n') append("<br>") else appendEscaped(text[index])
    }
}

private fun StringBuilder.appendEscaped(character: Char) {
    when (character) {
        '&' -> append("&amp;")
        '<' -> append("&lt;")
        '>' -> append("&gt;")
        '"' -> append("&quot;")
        else -> append(character)
    }
}

internal fun StringBuilder.appendEscaped(text: String) {
    text.forEach { appendEscaped(it) }
}

private fun escaped(text: String): String = buildString { appendEscaped(text) }
