package com.vibeskoding.familiar.core.render

import com.vibeskoding.familiar.core.design.Argb
import com.vibeskoding.familiar.core.terminal.CellStyle
import com.vibeskoding.familiar.core.terminal.after

/** The characters [start] until [end] have the colours a program chose; `null` is the colour of the page. */
public data class ColourRun(val start: Int, val end: Int, val foreground: Argb?, val background: Argb?)

/** What a program printed, with nothing hidden: [marks] says what the app wrote in place of what cannot be drawn. */
public data class TerminalText(
    val text: String,
    val marks: List<TextMark> = emptyList(),
    val colours: List<ColourRun> = emptyList(),
)

/** Stands where a sequence was left out that moves the cursor, clears or names something (US-022.4). */
private const val DROPPED = "\u241b"
private const val ESCAPE = '\u001b'
private const val BELL = '\u0007'
private const val LINE_FEED = '\n'
private const val COLOUR_FINAL = 'm'
private const val STRING_END = '\\'
private const val STRING_OPENERS = "]PX^_"
private const val LAST_COLOUR_PARAMETER = ';'
private val PARAMETERS = '0'..'?'
private val INTERMEDIATES = ' '..'/'
private val SEQUENCE_FINALS = '@'..'~'
private val ESCAPE_FINALS = '0'..'~'

/** A sequence that ends just before [end]; [colours] are its parameters when it sets colours, else `null`. */
private class Sequence(val end: Int, val colours: String?)

/**
 * [raw], the output of a program, with its colours. Every other control sequence is left out with a mark in its place,
 * and one that is not complete on its line stays, with its escape character shown: it could else hide what follows.
 * No text is ever concealed, and nothing here is sent to a terminal. A carriage return before a line feed belongs to
 * the line ending. Only for output: what a tool was asked to do is shown by [visibleText].
 *
 * Time and space O(n): the end of a string sequence is looked for once in each line.
 */
public fun terminalText(raw: String): TerminalText = TerminalReader(raw.replace("\r\n", "\n")).read()

private class TerminalReader(private val raw: String) {
    private val out = StringBuilder()
    private val marks = mutableListOf<TextMark>()
    private val colours = mutableListOf<ColourRun>()
    private var style = CellStyle.PLAIN

    /** No string sequence ends before this index; it was looked for already. */
    private var noStringEndBefore = 0

    fun read(): TerminalText {
        var taken = 0
        var index = raw.indexOf(ESCAPE)
        while (index >= 0) {
            val sequence = sequenceAt(index)
            if (sequence != null) {
                addText(raw.substring(taken, index))
                if (sequence.colours == null) addDropped() else style = style.after(sequence.colours)
                taken = sequence.end
            }
            index = raw.indexOf(ESCAPE, sequence?.end ?: (index + 1))
        }
        addText(raw.substring(taken))
        return TerminalText(out.toString(), marks, colours)
    }

    private fun addText(text: String) {
        if (text.isEmpty()) return
        val start = out.length
        val seen = visibleText(text)
        out.append(seen.text)
        seen.marks.mapTo(marks) { TextMark(start + it.start, start + it.end) }
        val foreground = style.foreground.toArgb()
        val background = style.background.toArgb()
        if (foreground != null || background != null) colours += ColourRun(start, out.length, foreground, background)
    }

    /** Several sequences in a row are one mark. */
    private fun addDropped() {
        val end = out.length
        if (marks.lastOrNull()?.end == end && out.endsWith(DROPPED)) return
        out.append(DROPPED)
        marks += TextMark(end, out.length)
    }

    private fun sequenceAt(escape: Int): Sequence? = when (raw.getOrNull(escape + 1)) {
        null -> null
        '[' -> controlSequence(escape + 2)
        in STRING_OPENERS -> stringEnd(escape + 2)?.let { Sequence(it, colours = null) }
        else -> endOf(INTERMEDIATES, escape + 1).takeIf { raw.isIn(ESCAPE_FINALS, it) }?.let { Sequence(it + 1, null) }
    }

    private fun controlSequence(start: Int): Sequence? {
        val parametersEnd = endOf(PARAMETERS, start)
        val final = endOf(INTERMEDIATES, parametersEnd)
        if (!raw.isIn(SEQUENCE_FINALS, final)) return null
        val parameters = raw.substring(start, parametersEnd)
        val isColour = final == parametersEnd && raw[final] == COLOUR_FINAL &&
            parameters.all { it <= LAST_COLOUR_PARAMETER }
        return Sequence(final + 1, parameters.takeIf { isColour })
    }

    private fun endOf(chars: CharRange, start: Int): Int {
        var end = start
        while (raw.isIn(chars, end)) end++
        return end
    }

    /** Where the string from [start] ends: after a bell or an escaped backslash on the same line. */
    private fun stringEnd(start: Int): Int? {
        if (start < noStringEndBefore) return null
        var index = start
        while (index < raw.length && raw[index] != LINE_FEED && terminatorAt(index) == 0) index++
        val terminator = terminatorAt(index)
        if (terminator == 0) noStringEndBefore = index
        return if (terminator == 0) null else index + terminator
    }

    /** How many characters end a string sequence at [index], 0 when it goes on. */
    private fun terminatorAt(index: Int): Int = when (raw.getOrNull(index)) {
        BELL -> 1
        ESCAPE -> if (raw.getOrNull(index + 1) == STRING_END) 2 else 0
        else -> 0
    }
}

private fun String.isIn(chars: CharRange, index: Int): Boolean = getOrNull(index)?.let { it in chars } == true

/** This text cut as [textPieces] cuts it, each piece with its own marks and colours. O(characters + marks). */
public fun TerminalText.pieces(): List<TerminalText> {
    var firstMark = 0
    var firstColour = 0
    return pieceRanges(text).map { (start, end) ->
        while (firstMark < marks.size && marks[firstMark].end <= start) firstMark++
        while (firstColour < colours.size && colours[firstColour].end <= start) firstColour++
        TerminalText(
            text = text.substring(start, end),
            marks = marks.subList(firstMark, marks.size).takeWhile { it.start < end }
                .map { TextMark((it.start - start).coerceAtLeast(0), minOf(it.end, end) - start) },
            colours = colours.subList(firstColour, colours.size).takeWhile { it.start < end }
                .map { it.copy(start = (it.start - start).coerceAtLeast(0), end = minOf(it.end, end) - start) },
        )
    }
}
