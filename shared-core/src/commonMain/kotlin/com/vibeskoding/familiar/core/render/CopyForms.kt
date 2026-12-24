package com.vibeskoding.familiar.core.render

/**
 * What a reply, a card or a table becomes on the clipboard (US-230). Every form of a table is made from the same
 * cells, so none of them forgets to make a formula safe.
 */

/** A spreadsheet may take a cell that starts like this, also after blanks or quotes, for a formula. */
private val FORMULA_START = Regex("""^[\s\p{Z}\uFEFF"]*[=+\-@\uFF1D\uFF0B\uFF0D\uFF20]""")
private val PLAIN_NUMBER = Regex("""^[\s\p{Z}]*[+-]?\d+(?:[.,]\d+)*%?[\s\p{Z}]*$""")
private val LONE_SIGN = Regex("""^[\s\p{Z}]*[=+\-@][\s\p{Z}]*$""")

/** Put before a formula, it makes the cell plain text (US-230.3). */
private const val TEXT_MARK = "'"

/** [cell] so that no spreadsheet runs it; a plain number and a lone sign run nothing and stay. O(length). */
public fun formulaSafe(cell: String): String {
    val isFormula = FORMULA_START.containsMatchIn(cell) && !PLAIN_NUMBER.matches(cell) && !LONE_SIGN.matches(cell)
    return if (isFormula) TEXT_MARK + cell else cell
}

private val CELL_SPACES = Regex("""\s+""")

private fun safeCell(cell: RichLine): String = formulaSafe(cell.text.replace(CELL_SPACES, " ").trim())

/** Every row of [table], the header first, each as wide as the header. */
private fun rowsOf(table: MarkdownBlock.Table): List<List<RichLine>> = listOf(table.header) + table.rows.map { row ->
    List(table.header.size) { row.getOrNull(it) ?: RichLine("") }
}

/** What separates the cells of a line in one spreadsheet or another: it depends on the settings of the person. */
private val DELIMITERS = charArrayOf(';', ',', '\t')

private val FORMULA_SIGNS = charArrayOf('=', '+', '-', '@', '\uFF1D', '\uFF0B', '\uFF0D', '\uFF20')

private fun isBeforeASign(character: Char): Boolean =
    character.isWhitespace() || character == '"' || character == '\uFEFF'

/**
 * [line] so that no field of it starts a formula, whichever of the delimiters a spreadsheet splits it at, also inside a
 * cell or a quoted one: the apostrophe goes right before the sign. O(length).
 */
private fun safeFields(line: String): String {
    val marks = BooleanArray(line.length)
    for (delimiter in DELIMITERS) {
        var from = 0
        while (from <= line.length) {
            val end = line.indexOf(delimiter, from).let { if (it < 0) line.length else it }
            var sign = from
            while (sign < end && isBeforeASign(line[sign])) sign++
            if (sign < end && line[sign] in FORMULA_SIGNS && startsFormula(line.substring(sign, end))) marks[sign] = true
            from = end + 1
        }
    }
    if (marks.none { it }) return line
    return buildString {
        line.forEachIndexed { index, character ->
            if (marks[index]) append(TEXT_MARK)
            append(character)
        }
    }
}

private fun startsFormula(field: String): Boolean {
    val text = field.trimEnd { isBeforeASign(it) }
    return formulaSafe(text) != text
}

/** [table] as tab-separated values with every row; a tab or a line break inside a cell becomes a space. */
public fun tabSeparated(table: MarkdownBlock.Table): String =
    rowsOf(table).joinToString("\n") { row -> safeFields(row.joinToString("\t", transform = ::safeCell)) }

/** A semicolon too: where it separates the cells, a part of an unquoted cell would become a cell of its own. */
private val CSV_MARKS = charArrayOf('"', ',', ';', '\n', '\r')

private fun csvCell(text: String): String =
    if (text.indexOfAny(CSV_MARKS) < 0) text else "\"" + text.replace("\"", "\"\"") + "\""

/** [table] as comma-separated values with every row. */
public fun commaSeparated(table: MarkdownBlock.Table): String =
    rowsOf(table).joinToString("\n") { row -> safeFields(row.joinToString(",") { csvCell(safeCell(it)) }) }

/**
 * The Markdown of [table] as written, but so that a paste into a spreadsheet splits no formula out of it: a tab
 * becomes a space, a line that would start like a formula gets the pipe Markdown allows there, and a formula after a
 * delimiter is made text.
 */
public fun tableMarkdown(table: MarkdownBlock.Table): String = table.source.replace('\t', ' ')
    .lineSequence()
    .joinToString("\n") { safeFields(if (FORMULA_START.containsMatchIn(it)) "| $it" else it) }

/** The Markdown [source], whose blocks are [blocks], with every table of it as [tableMarkdown]. O(length). */
public fun markdownCopy(source: String, blocks: List<MarkdownBlock>): String {
    val copy = StringBuilder()
    var from = 0
    for (table in tablesIn(blocks)) {
        val at = if (table.source.isEmpty()) -1 else source.indexOf(table.source, from)
        if (at >= 0) {
            copy.append(source, from, at).append(tableMarkdown(table))
            from = at + table.source.length
        }
    }
    return copy.append(source, from, source.length).toString()
}

private fun tablesIn(blocks: List<MarkdownBlock>): Sequence<MarkdownBlock.Table> = blocks.asSequence().flatMap { block ->
    when (block) {
        is MarkdownBlock.Table -> sequenceOf(block)
        is MarkdownBlock.Quote -> tablesIn(block.blocks)
        is MarkdownBlock.Items -> block.items.asSequence().flatMap { tablesIn(it.blocks) }
        is MarkdownBlock.Paragraph, is MarkdownBlock.Heading, is MarkdownBlock.Code, is MarkdownBlock.CodePart,
        is MarkdownBlock.Source, MarkdownBlock.Rule,
        -> emptySequence()
    }
}

/** The readable text of [blocks]: paragraphs apart, lists marked, the cells of a table tab separated. */
public fun readableText(blocks: List<MarkdownBlock>): String =
    blocks.map(::readable).filter(String::isNotEmpty).joinToString("\n\n")

private fun readable(block: MarkdownBlock): String = when (block) {
    is MarkdownBlock.Paragraph -> block.line.text

    is MarkdownBlock.Heading -> block.line.text

    is MarkdownBlock.Code -> block.text.removeSuffix("\n")

    is MarkdownBlock.CodePart -> block.text.removeSuffix("\n")

    is MarkdownBlock.Quote -> readableText(block.blocks)

    is MarkdownBlock.Items -> block.items.joinToString("\n") { item ->
        val body = item.blocks.map(::readable).filter(String::isNotEmpty).joinToString("\n")
        "${item.marker} ${taskMark(item)}${body.replace("\n", "\n  ")}"
    }

    is MarkdownBlock.Table -> tabSeparated(block)

    is MarkdownBlock.Source -> block.text

    MarkdownBlock.Rule -> "---"
}

private fun taskMark(item: MarkdownItem): String = when (item.isDone) {
    true -> "[x] "
    false -> "[ ] "
    null -> ""
}

/**
 * [blocks] as HTML from a closed list of tags: every text is escaped, a link leads only to the web or to mail, and
 * no style names a colour, so the colours of the place it is pasted into apply. O(characters + spans x log spans).
 */
public fun htmlOf(blocks: List<MarkdownBlock>): String = buildString { blocks.forEach { appendBlock(it) } }

private const val CELL_STYLE = "border: 1px solid; padding: 4px 8px"
private const val CODE_STYLE = "font-family: monospace"
private const val DEEPEST_HEADING = 6

private fun StringBuilder.appendBlock(block: MarkdownBlock) {
    when (block) {
        is MarkdownBlock.Paragraph -> tag("p") { appendLine(block.line) }

        is MarkdownBlock.Heading -> tag("h${block.level.coerceIn(1, DEEPEST_HEADING)}") { appendLine(block.line) }

        is MarkdownBlock.Code -> appendCode(block.text)

        is MarkdownBlock.CodePart -> appendCode(block.text)

        is MarkdownBlock.Quote -> tag("blockquote") { block.blocks.forEach { appendBlock(it) } }

        is MarkdownBlock.Items -> appendItems(block)

        is MarkdownBlock.Table -> appendTable(block)

        is MarkdownBlock.Source -> appendCode(block.text)

        MarkdownBlock.Rule -> append("<hr>")
    }
}

private inline fun StringBuilder.tag(name: String, attributes: String = "", content: StringBuilder.() -> Unit) {
    append('<').append(name).append(attributes).append('>')
    content()
    append("</").append(name).append('>')
}

private fun StringBuilder.appendCode(code: String) {
    tag("pre", " style=\"white-space: pre-wrap; $CODE_STYLE\"") { tag("code") { appendEscaped(code) } }
}

private fun StringBuilder.appendItems(list: MarkdownBlock.Items) {
    val first = list.items.firstOrNull()?.marker?.takeWhile(Char::isDigit)?.toIntOrNull()
    val name = if (first == null) "ul" else "ol"
    val start = if (first == null || first == 1) "" else " start=\"$first\""
    tag(name, start) {
        list.items.forEach { item ->
            tag("li") {
                append(taskMark(item))
                val only = item.blocks.singleOrNull()
                if (only is MarkdownBlock.Paragraph) appendLine(only.line) else item.blocks.forEach { appendBlock(it) }
            }
        }
    }
}

private fun StringBuilder.appendTable(table: MarkdownBlock.Table) {
    tag("table", " style=\"border-collapse: collapse\"") {
        tag("thead") { appendRow("th", table, table.header) }
        tag("tbody") { rowsOf(table).drop(1).forEach { appendRow("td", table, it) } }
    }
}

private fun StringBuilder.appendRow(cellTag: String, table: MarkdownBlock.Table, row: List<RichLine>) {
    tag("tr") {
        row.forEachIndexed { column, cell ->
            val side = when (table.alignments.getOrNull(column)) {
                ColumnAlignment.Centre -> "center"
                ColumnAlignment.End -> "right"
                ColumnAlignment.Start, null -> "left"
            }
            tag(cellTag, " align=\"$side\" style=\"$CELL_STYLE\"") {
                // A break would be a cell of its own in a spreadsheet; one space for each keeps the spans in place.
                val flat = cell.copy(text = cell.text.map { if (it.isWhitespace()) ' ' else it }.joinToString(""))
                if (startsFormula(flat.text.trimStart())) append(TEXT_MARK)
                appendLine(flat)
            }
        }
    }
}

private val WEB_OR_MAIL = Regex("""(?i)(?:https?://|mailto:)[^\s\p{Z}]+""")

/** The tags of one span, or none for a span that only the screen knows, or for a link that leads elsewhere. */
private fun tagsOf(style: InlineStyle): Pair<String, String>? = when (style) {
    InlineStyle.Bold -> "<strong>" to "</strong>"

    InlineStyle.Italic -> "<em>" to "</em>"

    InlineStyle.Strike -> "<del>" to "</del>"

    InlineStyle.Code -> "<code style=\"$CODE_STYLE\">" to "</code>"

    InlineStyle.Hidden, is InlineStyle.Path -> null

    is InlineStyle.Link -> style.target
        .takeIf { WEB_OR_MAIL.matches(it) && visibleText(it).marks.isEmpty() }
        ?.let { "<a href=\"${escaped(it)}\">" to "</a>" }
}

private class OpenTag(val end: Int, val close: String)

/** [line] with its spans as tags that lie within each other; a span that crosses another is closed with it. */
private fun StringBuilder.appendLine(line: RichLine) {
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

private fun StringBuilder.appendEscaped(text: String) {
    text.forEach { appendEscaped(it) }
}

private fun escaped(text: String): String = buildString { appendEscaped(text) }
