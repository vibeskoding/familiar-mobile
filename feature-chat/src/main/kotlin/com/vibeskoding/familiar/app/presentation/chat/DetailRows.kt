package com.vibeskoding.familiar.app.presentation.chat

import com.vibeskoding.familiar.core.render.DiffHunk
import com.vibeskoding.familiar.core.render.diffLines
import com.vibeskoding.familiar.core.render.diffStat
import com.vibeskoding.familiar.core.render.numberWidth
import com.vibeskoding.familiar.core.render.pieces
import com.vibeskoding.familiar.core.render.terminalText
import com.vibeskoding.familiar.core.render.textPieces
import com.vibeskoding.familiar.core.transcript.ToolResult

/** An open input, output or change shows this many lines and the rest when asked (US-022.2). */
private const val FIRST_LINES = 12

/** The lines of one row of a change: a row is laid out at once, and only the rows on the screen are. */
private const val DIFF_ROW_LINES = 40

/** The rows of what an open step holds. [open] are the keys the person opened in the line of the step. */
internal class DetailRows(private val open: Set<String>) {
    /** The rows of [text]; [heading] stands over the first. */
    fun ofText(key: String, heading: DetailHeading, name: String, text: String): List<ChatRow> {
        val all = "$key/all"
        val end = if (all in open) text.length else endOfLine(text, FIRST_LINES)
        val pieces = textPieces(text.substring(0, end)).mapIndexed { index, piece ->
            ChatRow.Detail(partKey(key, index), if (index == 0) heading else DetailHeading.None, name, piece)
        }
        return pieces + rest(all, text, end)
    }

    /** The rows of [text], which a program printed: its colours are drawn and nothing else of a terminal is. */
    fun ofOutput(key: String, heading: DetailHeading, text: String): List<ChatRow> {
        val all = "$key/all"
        val end = if (all in open) text.length else endOfLine(text, FIRST_LINES)
        val pieces = terminalText(text.substring(0, end)).pieces().mapIndexed { index, piece ->
            ChatRow.Output(partKey(key, index), if (index == 0) heading else DetailHeading.None, piece)
        }
        return pieces + rest(all, text, end)
    }

    fun ofResult(key: String, result: ToolResult): List<ChatRow> {
        val hasMore = result.pictures > 0 || result.omittedBytes != null
        val note = ChatRow.ResultNote("$key/note", result.pictures, result.omittedBytes).takeIf { hasMore }
        val hidden = result.note?.let { ofHidden("$key/system", it) }.orEmpty()
        return ofOutput(key, DetailHeading.Result, result.text) + listOfNotNull(note) + hidden
    }

    /** What a result held for the model: one closed line that opens to all of it, as plain text (US-189.3). */
    private fun ofHidden(key: String, text: String): List<ChatRow> {
        val expansion = expansionOf(key, isEmpty = false, open)
        val row = ChatRow.Step(key, StepKind.SystemNote, "", "", outcome = null, expansion)
        val body = if (expansion == Expansion.Open) ofText("$key/body", DetailHeading.None, "", text) else emptyList()
        return listOf(row) + body
    }

    private fun rest(key: String, text: String, end: Int): List<ChatRow> =
        if (end < text.length) listOf(ChatRow.ShowAll(key, lineCount(text))) else emptyList()

    /** The rows of the change [hunks]; none when it changes nothing. */
    fun ofChange(key: String, hunks: List<DiffHunk>): List<ChatRow> {
        val lines = diffLines(hunks)
        if (lines.isEmpty()) return emptyList()
        val all = "$key/all"
        val wrap = "$key/wrap"
        val shown = if (all in open) lines else lines.take(FIRST_LINES)
        val width = numberWidth(lines)
        val pieces = shown.chunked(DIFF_ROW_LINES).mapIndexed { index, piece ->
            ChatRow.Diff("$key/$index", piece, width, isWrapped = wrap in open)
        }
        return listOf(ChatRow.DiffHead(key, diffStat(hunks), wrap, isWrapped = wrap in open)) + pieces +
            listOfNotNull(ChatRow.ShowAll(all, lines.size).takeIf { shown.size < lines.size })
    }
}

/** Only the first part of a message has the plain key of its line. */
internal fun partKey(key: String, index: Int): String = if (index == 0) key else "$key/$index"

/** The lines of [text]; a line feed at its end ends the last one. O(n). */
internal fun lineCount(text: String): Int = when {
    text.isEmpty() -> 0
    text.endsWith('\n') -> text.count { it == '\n' }
    else -> text.count { it == '\n' } + 1
}

/** Where line number [count] of [text] ends, or its end when it has no more lines. A last line feed ends a line. */
private fun endOfLine(text: String, count: Int): Int {
    var end = -1
    repeat(count) {
        end = text.indexOf('\n', end + 1)
        if (end < 0) return text.length
    }
    return if (end == text.lastIndex) text.length else end
}
