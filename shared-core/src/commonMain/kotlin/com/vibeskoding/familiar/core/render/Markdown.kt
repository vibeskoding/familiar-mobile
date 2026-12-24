package com.vibeskoding.familiar.core.render

/** How a run of a [RichLine] is drawn. */
public sealed interface InlineStyle {
    public data object Bold : InlineStyle

    public data object Italic : InlineStyle

    public data object Strike : InlineStyle

    public data object Code : InlineStyle

    /** An escape the app wrote in place of a hidden character; not text of the source. */
    public data object Hidden : InlineStyle

    /** The words name the file or folder [path] of the computer; [isInCode] when they are drawn as code already. */
    public data class Path(val path: String, val isInCode: Boolean) : InlineStyle

    /** [target] is the address exactly as written: untrusted, and to be shown before it opens (SR-27). */
    public data class Link(val target: String) : InlineStyle
}

/** The characters [start] until [end] in one [style]. Spans may lie within each other. */
public data class InlineSpan(val start: Int, val end: Int, val style: InlineStyle)

/** Text that hides nothing, with its [spans]. */
public data class RichLine(val text: String, val spans: List<InlineSpan> = emptyList())

/** Where the cells of a table column stand. */
public enum class ColumnAlignment { Start, Centre, End }

/** One item of a list. [marker] is what stands before it, or [isDone] when it is a task. */
public data class MarkdownItem(val marker: String, val isDone: Boolean?, val blocks: List<MarkdownBlock>)

/**
 * A block of Markdown as plain data, so it can be parsed away from the screen and drawn by any screen. No block ever
 * names something to fetch: a picture is a link with its text, and raw HTML is text (SR-23).
 */
public enum class AlertKind { Note, Tip, Important, Warning, Caution }

public sealed interface MarkdownBlock {
    public data class Paragraph(val line: RichLine) : MarkdownBlock

    public data class Heading(val level: Int, val line: RichLine) : MarkdownBlock

    /**
     * Code exactly as written; [language] is the first word after the fence. [source] is its Markdown with the fences,
     * which begins at [sourceStart] of the parsed text; empty and negative when that is not known.
     */
    public data class Code(
        val language: String?,
        val text: String,
        val source: String = "",
        val sourceStart: Int = -1,
    ) : MarkdownBlock

    /** The piece [text] of the code [whole], for a list that draws only what is on the screen ([codeParts]). */
    public data class CodePart(val whole: Code, val text: String, val isFirst: Boolean, val isLast: Boolean) :
        MarkdownBlock

    /** A quote; one that starts with `[!NOTE]` or such is a note of that [alert] (US-204.2). */
    public data class Quote(val blocks: List<MarkdownBlock>, val alert: AlertKind? = null) : MarkdownBlock

    public data class Items(val items: List<MarkdownItem>) : MarkdownBlock

    /**
     * A table with as many [alignments] as [header] cells; a row may have fewer. [source] is its Markdown, which begins
     * at [sourceStart] of the parsed text; negative when that is not known.
     */
    public data class Table(
        val header: List<RichLine>,
        val alignments: List<ColumnAlignment>,
        val rows: List<List<RichLine>>,
        val source: String,
        val sourceStart: Int = -1,
    ) : MarkdownBlock

    public data object Rule : MarkdownBlock

    /** A part that is shown as it was written, because it is not drawn or would take too long. */
    public data class Source(val text: String) : MarkdownBlock
}

/** Splits Markdown into its blocks (pattern: strategy; the library behind it stays out of the domain). */
public fun interface MarkdownParser {
    /** The top-level blocks of [source], in order. It never fails: what it cannot read is [MarkdownBlock.Source]. */
    public fun parse(source: String): List<MarkdownBlock>
}
