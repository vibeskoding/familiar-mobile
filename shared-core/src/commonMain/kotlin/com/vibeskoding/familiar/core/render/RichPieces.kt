package com.vibeskoding.familiar.core.render

/**
 * [line] cut like [textPieces], each piece with the parts of the spans that lie in it. O(characters + spans), plus one
 * step for every piece a span reaches into.
 */
public fun richPieces(line: RichLine): List<RichLine> {
    val texts = textPieces(line.text)
    if (texts.size == 1) return listOf(line)
    val spans = line.spans.sortedBy { it.start }
    var next = 0
    var open = emptyList<InlineSpan>()
    var start = 0
    return texts.map { text ->
        val end = start + text.length
        while (next < spans.size && spans[next].start < end) next++.also { open = open + spans[it] }
        val piece = RichLine(text, open.mapNotNull { it.within(start, end) })
        // The break between two pieces stands for the line feed, when there is one.
        start = if (line.text.getOrNull(end) == '\n') end + 1 else end
        open = open.filter { it.end > start }
        piece
    }
}

private fun InlineSpan.within(from: Int, until: Int): InlineSpan? {
    val first = maxOf(start, from)
    val last = minOf(end, until)
    return if (first < last) InlineSpan(first - from, last - from, style) else null
}

/** The text of [block] without its marks, for a screen reader or a one-line summary. O(characters). */
public fun plainText(block: MarkdownBlock): String = when (block) {
    is MarkdownBlock.Paragraph -> block.line.text
    is MarkdownBlock.Heading -> block.line.text
    is MarkdownBlock.Code -> visibleText(block.text).text
    is MarkdownBlock.CodePart -> visibleText(block.text).text
    is MarkdownBlock.Quote -> plainText(block.blocks)
    is MarkdownBlock.Items -> block.items.joinToString("\n") { plainText(it.blocks) }
    is MarkdownBlock.Table -> block.lines().joinToString("\n") { row -> row.joinToString(" ") { it.text } }
    is MarkdownBlock.Source -> visibleText(block.text).text
    MarkdownBlock.Rule -> ""
}

private fun plainText(blocks: List<MarkdownBlock>): String = blocks.joinToString("\n", transform = ::plainText)

private fun MarkdownBlock.Table.lines(): List<List<RichLine>> = listOf(header) + rows

private val CELL_BREAKS = Regex("""[\t\r\n]+""")

/** [table] as tab-separated values with every row; a tab or a line break inside a cell becomes a space. */
public fun tabSeparated(table: MarkdownBlock.Table): String = table.lines()
    .joinToString("\n") { row -> row.joinToString("\t") { it.text.replace(CELL_BREAKS, " ") } }
