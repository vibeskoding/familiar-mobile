package com.vibeskoding.familiar.ui.system.render

import com.vibeskoding.familiar.core.render.AlertKind
import com.vibeskoding.familiar.core.render.ColumnAlignment
import com.vibeskoding.familiar.core.render.MarkdownBlock
import com.vibeskoding.familiar.core.render.MarkdownItem
import com.vibeskoding.familiar.core.render.MarkdownParser
import com.vibeskoding.familiar.core.render.RichLine
import com.vibeskoding.familiar.core.render.withPaths
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension
import org.commonmark.ext.gfm.tables.TableBlock
import org.commonmark.ext.gfm.tables.TableCell
import org.commonmark.ext.gfm.tables.TableHead
import org.commonmark.ext.gfm.tables.TableRow
import org.commonmark.ext.gfm.tables.TablesExtension
import org.commonmark.ext.task.list.items.TaskListItemMarker
import org.commonmark.ext.task.list.items.TaskListItemsExtension
import org.commonmark.node.Block
import org.commonmark.node.BlockQuote
import org.commonmark.node.BulletList
import org.commonmark.node.FencedCodeBlock
import org.commonmark.node.HardLineBreak
import org.commonmark.node.Heading
import org.commonmark.node.HtmlBlock
import org.commonmark.node.IndentedCodeBlock
import org.commonmark.node.LinkReferenceDefinition
import org.commonmark.node.ListItem
import org.commonmark.node.Node
import org.commonmark.node.OrderedList
import org.commonmark.node.Paragraph
import org.commonmark.node.SoftLineBreak
import org.commonmark.node.ThematicBreak
import org.commonmark.parser.IncludeSourceSpans
import org.commonmark.parser.Parser

/**
 * Deepest list or quote that is drawn. A technical safeguard: each level narrows the text and costs stack, and past
 * this no phone has room for a word. Deeper text stays, as text of the last level.
 */
private const val DEEPEST_LEVEL = 32

private const val BULLET = "\u2022"

private val ALERT_MARKS = AlertKind.entries.associateBy { "[!${it.name.uppercase()}]" }

/**
 * The Markdown of GitHub (tables, task lists, struck text) through commonmark-java. The library looks at raw HTML
 * only to keep it as text. Time O(n) for ordinary text; the depth is limited, so deep nesting costs no more.
 */
object NativeMarkdown : MarkdownParser {
    private val parser: Parser = Parser.builder()
        .extensions(
            listOf(TablesExtension.create(), StrikethroughExtension.create(), TaskListItemsExtension.create()),
        )
        .includeSourceSpans(IncludeSourceSpans.BLOCKS)
        .maxOpenBlockParsers(DEEPEST_LEVEL)
        .build()

    override fun parse(source: String): List<MarkdownBlock> = BlockReader(source).blocksIn(parser.parse(source))
}

/** Turns the nodes of one [source] into blocks. */
private class BlockReader(private val source: String) {
    fun blocksIn(parent: Node): List<MarkdownBlock> = childrenOf(parent).mapNotNull(::blockOf).toList()

    private fun blockOf(node: Node): MarkdownBlock? = when (node) {
        is Paragraph -> MarkdownBlock.Paragraph(richLine(node))
        is Heading -> MarkdownBlock.Heading(node.level, richLine(node))
        is FencedCodeBlock -> fencedOf(node)
        is IndentedCodeBlock -> MarkdownBlock.Code(language = null, node.literal.removeSuffix("\n"))
        is HtmlBlock -> MarkdownBlock.Source(node.literal)
        is BlockQuote -> quoteOf(node)
        is BulletList -> MarkdownBlock.Items(itemsOf(node) { BULLET })
        is OrderedList -> orderedItems(node)
        is ThematicBreak -> MarkdownBlock.Rule
        is TableBlock -> tableOf(node)
        is LinkReferenceDefinition -> null
        else -> (node as? Block)?.let { MarkdownBlock.Source(sourceOf(it)) }
    }

    /**
     * A quote whose first line is nothing but a mark such as `[!NOTE]` and that says something after it is a note; the
     * mark is judged as written, so an escaped one stays text (US-204.2).
     */
    private fun quoteOf(quote: BlockQuote): MarkdownBlock {
        val alert = (quote.firstChild as? Paragraph)?.let(::cutMark)
        return MarkdownBlock.Quote(blocksIn(quote), alert)
    }

    /** Takes the mark out of [opening] and says which note it names; `null`, and nothing taken, without one. */
    private fun cutMark(opening: Paragraph): AlertKind? {
        val alert = ALERT_MARKS[sourceOf(opening).substringBefore('\n').trim().uppercase()]
        val end = childrenOf(opening).firstOrNull { it is SoftLineBreak || it is HardLineBreak }
        return alert?.takeIf { end != null || opening.next != null }?.also {
            val mark = childrenOf(opening).takeWhile { node -> node !== end }.toList() + listOfNotNull(end)
            mark.forEach(Node::unlink)
            if (opening.firstChild == null) opening.unlink()
        }
    }

    private fun fencedOf(fence: FencedCodeBlock) = MarkdownBlock.Code(
        language = languageOf(fence.info),
        text = fence.literal.removeSuffix("\n"),
        source = sourceOf(fence),
        sourceStart = fence.sourceSpans.firstOrNull()?.inputIndex ?: -1,
    )

    private fun orderedItems(list: OrderedList): MarkdownBlock {
        val first = list.markerStartNumber ?: 1
        val delimiter = list.markerDelimiter ?: "."
        return MarkdownBlock.Items(itemsOf(list) { "${first + it}$delimiter" })
    }

    private fun itemsOf(list: Node, marker: (Int) -> String): List<MarkdownItem> =
        childrenOf(list).filterIsInstance<ListItem>().mapIndexed { index, item ->
            val task = item.firstChild as? TaskListItemMarker
            MarkdownItem(marker(index), task?.isChecked, blocksIn(item))
        }.toList()

    private fun tableOf(table: TableBlock): MarkdownBlock {
        val head = childrenOf(table).filterIsInstance<TableHead>().flatMap(::childrenOf).firstOrNull()
        val header = head?.let(::cellsOf).orEmpty()
        val rows = childrenOf(table).filterNot { it is TableHead }.flatMap(::childrenOf).filterIsInstance<TableRow>()
        return MarkdownBlock.Table(
            header = header.map(::richLine),
            alignments = header.map { alignmentOf(it.alignment) },
            // The rows are read before the header is known to be wider or narrower: a cell without a column is cut.
            rows = rows.map { row -> cellsOf(row).take(header.size).map(::richLine) }.toList(),
            source = sourceOf(table),
            sourceStart = table.sourceSpans.firstOrNull()?.inputIndex ?: -1,
        )
    }

    private fun cellsOf(row: Node): List<TableCell> = childrenOf(row).filterIsInstance<TableCell>().toList()

    private fun sourceOf(block: Block): String {
        val spans = block.sourceSpans
        if (spans.isEmpty()) return ""
        val last = spans.last()
        return source.substring(spans.first().inputIndex, last.inputIndex + last.length)
    }
}

internal fun childrenOf(node: Node): Sequence<Node> = generateSequence(node.firstChild) { it.next }

private fun richLine(node: Node): RichLine = InlineReader().read(node).withPaths()

private fun languageOf(info: String?): String? = info?.trim()?.takeWhile { !it.isWhitespace() }?.ifEmpty { null }

private fun alignmentOf(alignment: TableCell.Alignment?): ColumnAlignment = when (alignment) {
    TableCell.Alignment.CENTER -> ColumnAlignment.Centre
    TableCell.Alignment.RIGHT -> ColumnAlignment.End
    TableCell.Alignment.LEFT, null -> ColumnAlignment.Start
}
