package com.vibeskoding.familiar.core.render

/*
 * The Markdown forms of a copy, so that a paste into a spreadsheet splits no formula out of a table (US-230.3). Every
 * cell of every table line and of every CSV or TSV block is made text; other code and prose stay as written. Where a
 * block stands is what the parser says, never a reading of the lines of its own.
 */

/** The fences whose text is Markdown again: a table or a CSV block can stand inside. */
private val DOCUMENT_WORDS = setOf("markdown", "md")

/** `|---|:-:|`, the line under the header of a table: its dashes are no formula. */
private val RULE_ROW = Regex("""^[\s>]*+\|?+\s*+:?+-++:?+\s*+(?:\|\s*+:?+-++:?+\s*+)*+\|?+\s*+$""")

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
 * The Markdown [source] as it is copied: each table and each CSV or TSV block that [parser] draws is guarded where it
 * stands. Where a place is not known or does not hold that block, or when a block of the result still has a cell that
 * would run, all of it is guarded. O(length), and once more for each document fence inside another.
 */
public fun markdownCopy(source: String, parser: MarkdownParser): String {
    val copy = StringBuilder()
    var from = 0
    var isPlaced = true
    for (block in guardedBlocks(parser.parse(source), parser)) {
        val place = placeOf(block)
        isPlaced = place.start >= from && source.startsWith(place.source, place.start)
        if (!isPlaced) break
        copy.append(source, from, place.start).append(guardedCopy(block))
        from = place.start + place.source.length
    }
    copy.append(source, from, source.length)
    val guarded = copy.toString()
    val isWhole = isPlaced && guardedBlocks(parser.parse(guarded), parser).all { isSafe(it, parser) }
    return if (isWhole) guarded else guardedLines(source)
}

/** Where a block stands in the text it was read from. */
private class Place(val source: String, val start: Int)

private fun placeOf(block: MarkdownBlock): Place = when (block) {
    is MarkdownBlock.Table -> Place(block.source, block.sourceStart)

    is MarkdownBlock.Code -> Place(block.source, if (block.source.isEmpty()) -1 else block.sourceStart)

    is MarkdownBlock.Paragraph,
    is MarkdownBlock.Heading,
    is MarkdownBlock.CodePart,
    is MarkdownBlock.Quote,
    is MarkdownBlock.Items,
    MarkdownBlock.Rule,
    is MarkdownBlock.Source,
    -> Place("", -1)
}

private fun guardedCopy(block: MarkdownBlock): String = when (block) {
    is MarkdownBlock.Table -> tableMarkdown(block)

    is MarkdownBlock.Code ->
        if (isTableSource(block.language)) safeLines(block.source) else guardedLines(block.source)

    is MarkdownBlock.Paragraph,
    is MarkdownBlock.Heading,
    is MarkdownBlock.CodePart,
    is MarkdownBlock.Quote,
    is MarkdownBlock.Items,
    MarkdownBlock.Rule,
    is MarkdownBlock.Source,
    -> guardedLines(placeOf(block).source)
}

private fun isSafe(block: MarkdownBlock, parser: MarkdownParser): Boolean = when (block) {
    is MarkdownBlock.Table -> (sequenceOf(block.header) + block.rows.asSequence())
        .all { row -> row.all { formulaSafe(it.text.trim()) == it.text.trim() } }

    is MarkdownBlock.Code -> if (isTableSource(block.language)) {
        safeLines(block.text) == block.text
    } else {
        guardedBlocks(parser.parse(block.text), parser).all { isSafe(it, parser) }
    }

    is MarkdownBlock.Paragraph,
    is MarkdownBlock.Heading,
    is MarkdownBlock.CodePart,
    is MarkdownBlock.Quote,
    is MarkdownBlock.Items,
    MarkdownBlock.Rule,
    is MarkdownBlock.Source,
    -> false
}

/** The tables, the CSV and TSV blocks and the documents that hold one of them, in the order they stand. */
private fun guardedBlocks(blocks: List<MarkdownBlock>, parser: MarkdownParser): Sequence<MarkdownBlock> =
    blocks.asSequence().flatMap { block ->
        when (block) {
            is MarkdownBlock.Table -> sequenceOf(block)

            is MarkdownBlock.Code -> if (needsGuard(block, parser)) sequenceOf(block) else emptySequence()

            is MarkdownBlock.Quote -> guardedBlocks(block.blocks, parser)

            is MarkdownBlock.Items -> block.items.asSequence().flatMap { guardedBlocks(it.blocks, parser) }

            is MarkdownBlock.Paragraph, is MarkdownBlock.Heading, is MarkdownBlock.CodePart,
            is MarkdownBlock.Source, MarkdownBlock.Rule,
            -> emptySequence()
        }
    }

private fun needsGuard(code: MarkdownBlock.Code, parser: MarkdownParser): Boolean {
    val isDocument = fenceWord(code.language) in DOCUMENT_WORDS
    return isTableSource(code.language) || (isDocument && guardedBlocks(parser.parse(code.text), parser).any())
}
