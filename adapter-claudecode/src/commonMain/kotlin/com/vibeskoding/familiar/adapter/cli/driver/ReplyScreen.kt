package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.core.terminal.CellTone
import com.vibeskoding.familiar.core.terminal.TerminalScreen

private const val MARKER = "●"
private const val PROMPT = "❯"
private const val TOOL_RESULT = "⎿"

/** The rows of a reply block are indented by this many columns; its first one has the marker there. */
private const val BLOCK_INDENT = 2

/** A row indented further than this part of the text's width is a notice of the CLI, not reply text. */
private const val NOTICE_INDENT_PART = 3

/** The CLI draws its notices below a stretch of empty rows; rendered Markdown never has this many in a row. */
private const val MAX_BLANK_ROWS = 2

/** A line that was wrapped by the CLI ends within this many columns of the width, counting its next word. */
private const val WRAP_SLACK = 6

/** A tool call header, e.g. `Bash(ls)` or `general-purpose(…)`: never reply text. */
private val TOOL_CALL = Regex("""^(?:[A-Z]\w*|[a-z][\w-]*-[\w-]+)(?: \w+)?\(""")

/** The collapsed line of tool activity; its marker blinks, so it can look like a reply row. */
private val TOOL_SUMMARY = Regex(
    """^(?:Running|Ran|Reading|Read|Searching|Searched|Listing|Listed|Writing|Wrote|Updating|Updated|Editing|""" +
        """Edited|Calling|Called|Fetching|Fetched)\b.*(?:…|\b(?:shell commands?|files?|patterns?|""" +
        """director(?:y|ies)|tools?)\b)""",
)

/** The status row when its spinner is between two frames. */
private val STATUS = Regex("""…\s*\(\d+(?:m \d+)?s\b""")

/** A warning of the CLI, drawn above the message box in the indent of a reply. */
private val WARNING = Regex("""^\s*⚠""")
private val DIALOG = Regex("""Do you want to |Esc to cancel|Enter to select|❯ \d\. """)

/** Rows of a block that are not words of a paragraph (a list, a quote, a fence, a table): nothing is joined to them. */
private val NO_JOIN = Regex("""^\s*(?:[-*+] |\d{1,3}[.)] |[│┌├└╭╰|>])""")

/** A reply block on the screen: its [lines] as drawn, to read the next screen with, and its [text] unwrapped. */
internal data class ReplyScreen(val lines: List<String>, val text: List<String>)

/**
 * The reply being written, read from the screen of an attached session (layout seen on 2.1.348, the reader of
 * familiar-vscode `screen-reply.js`), or null when the screen does not say so with confidence: a dialog, a tool row,
 * the status row or the message box is never returned as reply text. The head of a long reply leaves the screen; what
 * stays is then continued from [previous], the lines read before, when two of its lines are found there.
 * O(rows x columns + lines of the reply).
 */
internal fun replyOn(drawn: TerminalScreen, previous: List<String>? = null): ReplyScreen? {
    val pane = drawn.sidePane()
    val width = pane?.border ?: drawn.columns
    // A pane whose border is not found would put the file it shows into the reply.
    val isUnknown = pane == null && drawn.hasSidePaneButton()
    val lines = if (isUnknown) null else ReplyRows(drawn.withoutSidePane(), width).block(previous)
    return lines?.let { replyOf(it, width) }
}

/** The reply of the [block] read from the screen, or null when it is something the CLI draws. */
private fun replyOf(block: List<String>, width: Int): ReplyScreen? {
    val lines = block.dropLastWhile(::isTrailer)
    val first = lines.firstOrNull()?.trim().orEmpty()
    val isChrome = first.isEmpty() || TOOL_CALL.containsMatchIn(first) || TOOL_SUMMARY.containsMatchIn(first) ||
        lines.any(DIALOG::containsMatchIn)
    return if (isChrome) null else ReplyScreen(lines, unwrap(lines, width))
}

private fun isTrailer(line: String) = line.isEmpty() || TOOL_SUMMARY.containsMatchIn(line.trim())

/** The rows of [screen] above its message box; the conversation is wrapped at [width] columns. */
private class ReplyRows(private val screen: TerminalScreen, val width: Int) {
    /** The upper rule of the message box, or null when the screen has none. */
    private val end: Int? = screen.boxRules()?.first

    private fun text(row: Int) = screen.rows[row].text

    fun block(previous: List<String>?): List<String>? {
        val end = end ?: return null
        val marker = (end - 1 downTo 0).firstOrNull { isPrompt(it) || isMarker(it) }
        return when {
            marker == null -> previous?.let(::continued)

            isMarker(marker) && screen.rows[marker].tone(0) == CellTone.Text ->
                collect(marker + 1, mutableListOf(text(marker).drop(BLOCK_INDENT)))

            else -> null
        }
    }

    /** A message of the person: what stands above it is not the reply that is being written. */
    private fun isPrompt(row: Int) = text(row).startsWith(PROMPT) && screen.rows[row].hasBackground(0)

    private fun isMarker(row: Int) = text(row).startsWith(MARKER)

    /** True where a reply block ends: the status row, a notice, the CLI's secondary text. */
    private fun endsBlock(row: Int): Boolean {
        val line = text(row)
        val indent = screen.rows[row].indent
        val isOutside = indent < BLOCK_INDENT || indent > width / NOTICE_INDENT_PART
        val isNotice = STATUS.containsMatchIn(line) || WARNING.containsMatchIn(line)
        val isSecondary = screen.rows[row].tone(indent) == CellTone.Grey && !isToolResult(line)
        return isOutside || isNotice || isSecondary
    }

    private fun isToolResult(line: String) = line.trimStart().startsWith(TOOL_RESULT)

    /** The rows of the block from [start] on, added to [block]. */
    private fun collect(start: Int, block: MutableList<String>): List<String> {
        val last = end ?: 0
        var blank = 0
        var row = start
        while (row < last && blank <= MAX_BLANK_ROWS && !cuts(row)) {
            val line = text(row)
            blank = if (line.isEmpty()) blank + 1 else 0
            block += line.drop(BLOCK_INDENT)
            row += 1
        }
        // A tool row under its header: the paragraph above it is that header, not the reply.
        val isToolRow = row < last && blank <= MAX_BLANK_ROWS && !endsBlock(row)
        if (isToolRow) {
            while (block.isNotEmpty() && block.last().isNotEmpty()) block.removeAt(block.lastIndex)
        }
        return block
    }

    private fun cuts(row: Int) = text(row).isNotEmpty() && (endsBlock(row) || isToolResult(text(row)))

    /** [previous] and what is on the screen, when the block on the screen started before its first row. */
    private fun continued(previous: List<String>): List<String>? {
        val top = screen.rows.indexOfFirst { it.text.isNotEmpty() }
        val isInside = top >= 0 && top < (end ?: 0) && !endsBlock(top)
        return if (isInside) joined(previous, collect(top, mutableListOf())) else null
    }
}

/** [previous] up to the latest place its lines match the first two of [visible], then [visible]; null without one. */
private fun joined(previous: List<String>, visible: List<String>): List<String>? {
    val next = (1 until visible.size).firstOrNull { visible[it].isNotEmpty() } ?: return null
    val at = (previous.size - next - 1 downTo 0)
        .firstOrNull { previous[it] == visible[0] && previous[it + next] == visible[next] }
    return at?.let { previous.subList(0, it) + visible }
}

/** Undoes the CLI's own word wrapping, so that the app wraps at its own width. O(characters). */
private fun unwrap(lines: List<String>, width: Int): List<String> {
    val joined = mutableListOf<StringBuilder>()
    var previous = 0
    for (line in lines) {
        val word = line.trimStart().substringBefore(' ')
        val isWrapped = previous > 0 && line.isNotEmpty() && !NO_JOIN.containsMatchIn(line) &&
            previous + 1 + word.length > width - WRAP_SLACK
        if (isWrapped) joined.last().append(' ').append(line.trimStart()) else joined += StringBuilder(line)
        previous = if (line.isEmpty()) 0 else line.length + BLOCK_INDENT
    }
    return joined.map(StringBuilder::toString)
}
