package com.vibeskoding.familiar.core.render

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
        is MarkdownBlock.Code -> appendCode(spreadsheetSafe(block.language, block.text))
        is MarkdownBlock.CodePart -> appendCode(spreadsheetSafe(block.whole.language, block.text))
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
            tag(cellTag, """ align="$side" style="$CELL_STYLE"""") {
                // A break would be a cell of its own in a spreadsheet; one space for each keeps the spans in place.
                val flat = cell.copy(text = cell.text.map { if (it.isWhitespace()) ' ' else it }.joinToString(""))
                if (flat.text.trim().let { formulaSafe(it) != it }) append(TEXT_MARK)
                appendLine(flat)
            }
        }
    }
}
