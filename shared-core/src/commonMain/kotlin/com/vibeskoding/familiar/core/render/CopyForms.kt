package com.vibeskoding.familiar.core.render

/*
 * What a reply, a card or a table becomes on the clipboard as text (US-230); [htmlOf] is its formatted form. Every form
 * of a table is made from the same cells, so none of them forgets to make a formula safe.
 */

private val CELL_SPACES = Regex("""\s+""")

private fun safeCell(cell: RichLine): String = formulaSafe(cell.text.replace(CELL_SPACES, " ").trim())

/** Every row of [table], the header first, each as wide as the header. */
internal fun rowsOf(table: MarkdownBlock.Table): List<List<RichLine>> = listOf(table.header) + table.rows.map { row ->
    List(table.header.size) { row.getOrNull(it) ?: RichLine("") }
}

/** [table] as tab-separated values with every row; a tab or a line break inside a cell becomes a space. */
public fun tabSeparated(table: MarkdownBlock.Table): String =
    rowsOf(table).joinToString("\n") { row -> safeFields(row.joinToString("\t", transform = ::safeCell), CELL_EDGES) }

/** A semicolon too: where it separates the cells, a part of an unquoted cell would become a cell of its own. */
private val CSV_MARKS = charArrayOf('"', ',', ';', '\n', '\r')

private fun csvCell(text: String): String =
    if (text.indexOfAny(CSV_MARKS) < 0) text else "\"" + text.replace("\"", "\"\"") + "\""

/** [table] as comma-separated values with every row. */
public fun commaSeparated(table: MarkdownBlock.Table): String =
    rowsOf(table).joinToString("\n") { row -> safeFields(row.joinToString(",") { csvCell(safeCell(it)) }, CELL_EDGES) }

/** The readable text of [blocks]: paragraphs apart, lists marked, the cells of a table tab separated. */
public fun readableText(blocks: List<MarkdownBlock>): String =
    blocks.map(::readable).filter(String::isNotEmpty).joinToString("\n\n")

private fun readable(block: MarkdownBlock): String = when (block) {
    is MarkdownBlock.Paragraph -> block.line.text

    is MarkdownBlock.Heading -> block.line.text

    is MarkdownBlock.Code -> spreadsheetSafe(block.language, block.text).removeSuffix("\n")

    is MarkdownBlock.CodePart -> spreadsheetSafe(block.whole.language, block.text).removeSuffix("\n")

    is MarkdownBlock.Quote -> readableText(block.blocks)

    is MarkdownBlock.Items -> block.items.joinToString("\n") { item ->
        val body = item.blocks.map(::readable).filter(String::isNotEmpty).joinToString("\n")
        "${item.marker} ${taskMark(item)}${body.replace("\n", "\n  ")}"
    }

    is MarkdownBlock.Table -> tabSeparated(block)

    is MarkdownBlock.Source -> block.text

    MarkdownBlock.Rule -> "---"
}

internal fun taskMark(item: MarkdownItem): String = when (item.isDone) {
    true -> "[x] "
    false -> "[ ] "
    null -> ""
}
