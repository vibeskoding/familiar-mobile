package com.vibeskoding.familiar.core.render

/*
 * The Markdown forms of a copy, so that a paste into a spreadsheet splits no formula out of a table (US-230.3). Every
 * cell of every table line is made text; code and prose stay as written.
 */

/** `|---|:-:|`, the line under the header of a table: its dashes are no formula. */
private val RULE_ROW = Regex("""^[\s>]*+\|?+\s*+:?+-++:?+\s*+(?:\|\s*+:?+-++:?+\s*+)*+\|?+\s*+$""")

/** The opening line of a fence of CSV or TSV, also in a quote; the fence itself is the first group. */
private val TABLE_FENCE = Regex("""^[ \t>]*+(`{3,}+|~{3,}+)[ \t]*+(?:csv|tsv)(?![\w-]).*""", RegexOption.IGNORE_CASE)

/**
 * [lines] of a table as written, but with a tab as a space and an apostrophe before every cell that starts like a
 * formula, also behind the marks of bold or code. O(length).
 */
private fun guardedLines(lines: String): String = lines.replace('\t', ' ')
    .lineSequence()
    .joinToString("\n") { if (RULE_ROW.matches(it)) it else safeFields(it, MARKDOWN_EDGES) }

/** The Markdown of [table] as it is copied. */
public fun tableMarkdown(table: MarkdownBlock.Table): String = guardedLines(table.source)

/**
 * The Markdown [source] as it is copied: each table that [parser] draws is guarded where it stands. Where a place is
 * not known or does not hold that table, everything from there on is guarded; and when a table of the result still has
 * a cell that would run, all of it is. O(length).
 */
public fun markdownCopy(source: String, parser: MarkdownParser): String {
    val copy = StringBuilder()
    var from = 0
    for (table in tablesIn(parser.parse(source))) {
        val start = table.sourceStart
        if (start < from || !source.startsWith(table.source, start)) {
            copy.append(guardedLines(source.substring(from)))
            from = source.length
            break
        }
        copy.append(source, from, start).append(tableMarkdown(table))
        from = start + table.source.length
    }
    copy.append(source, from, source.length)
    val guarded = copy.toString()
    return guardedFences(if (tablesIn(parser.parse(guarded)).all(::isSafe)) guarded else guardedLines(source))
}

/**
 * [source] with the lines of every CSV and TSV fence made text. A fence that is never closed reaches to the end, and no
 * line is read as a table, so nothing in it can fail. O(length).
 */
private fun guardedFences(source: String): String {
    var fence: String? = null
    return source.split('\n').joinToString("\n") { line ->
        val open = fence
        when {
            open == null -> line.also { fence = TABLE_FENCE.matchEntire(line.trimEnd('\r'))?.groupValues?.get(1) }

            line.trimStart(' ', '\t', '>').trimEnd().let { it.startsWith(open) && it.all(open.first()::equals) } ->
                line.also { fence = null }

            else -> safeFields(line, CELL_EDGES)
        }
    }
}

private fun isSafe(table: MarkdownBlock.Table): Boolean = (sequenceOf(table.header) + table.rows.asSequence())
    .all { row -> row.all { formulaSafe(it.text.trim()) == it.text.trim() } }

private fun tablesIn(blocks: List<MarkdownBlock>): Sequence<MarkdownBlock.Table> =
    blocks.asSequence().flatMap(::tablesOf)

private fun tablesOf(block: MarkdownBlock): Sequence<MarkdownBlock.Table> = when (block) {
    is MarkdownBlock.Table -> sequenceOf(block)

    is MarkdownBlock.Quote -> tablesIn(block.blocks)

    is MarkdownBlock.Items -> block.items.asSequence().flatMap { tablesIn(it.blocks) }

    is MarkdownBlock.Paragraph, is MarkdownBlock.Heading, is MarkdownBlock.Code, is MarkdownBlock.CodePart,
    is MarkdownBlock.Source, MarkdownBlock.Rule,
    -> emptySequence()
}
