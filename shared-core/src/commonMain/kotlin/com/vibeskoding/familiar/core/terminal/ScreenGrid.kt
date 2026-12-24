package com.vibeskoding.familiar.core.terminal

internal const val BLANK: String = " "

private class GridRow(columns: Int, style: CellStyle) {
    val glyphs = Array(columns) { BLANK }
    val styles = Array(columns) { style }
}

/**
 * The cells of one screen. Erased cells take the background of [style]. Rows and columns must be inside the grid; the
 * emulator clamps them. Every function is O(cells it changes), a scroll O(rows).
 */
internal class ScreenGrid(val columns: Int, val height: Int) {
    var style: CellStyle = CellStyle.PLAIN
    private val rows = MutableList(height) { GridRow(columns, CellStyle.PLAIN) }

    private fun blankRow() = GridRow(columns, erased())

    private fun erased() = CellStyle(background = style.background)

    /** Puts [glyph], [width] columns wide, at [column]; a wide character it cuts in half is erased. */
    fun put(row: Int, column: Int, glyph: String, width: Int) {
        splitWide(row, column)
        splitWide(row, column + width)
        val target = rows[row]
        for (at in column until minOf(column + width, columns)) {
            target.glyphs[at] = if (at == column) glyph else ""
            target.styles[at] = style
        }
    }

    /** Adds a combining [mark] to the character at or before [column]. */
    fun join(row: Int, column: Int, mark: String) {
        val glyphs = rows[row].glyphs
        val at = if (glyphs[column].isEmpty() && column > 0) column - 1 else column
        if (glyphs[at].length < MAX_GLYPH_CHARS) glyphs[at] += mark
    }

    /** A wide character that starts before [column] and ends in it is no longer whole. */
    private fun splitWide(row: Int, column: Int) {
        if (column !in 1 until columns) return
        val target = rows[row]
        if (target.glyphs[column].isNotEmpty()) return
        target.glyphs[column] = BLANK
        target.glyphs[column - 1] = BLANK
    }

    fun erase(row: Int, from: Int, to: Int) {
        splitWide(row, from)
        splitWide(row, to)
        val target = rows[row]
        val blank = erased()
        for (at in from until minOf(to, columns)) {
            target.glyphs[at] = BLANK
            target.styles[at] = blank
        }
    }

    /** Moves the cells of [row] from [column] on by [count] to the right, or to the left when it is negative. */
    fun shift(row: Int, column: Int, count: Int) {
        splitWide(row, column)
        val target = rows[row]
        val glyphs = target.glyphs.copyOf()
        val styles = target.styles.copyOf()
        val blank = erased()
        for (at in column until columns) {
            val from = at - count
            val isInside = from in column until columns
            target.glyphs[at] = if (isInside) glyphs[from] else BLANK
            target.styles[at] = if (isInside) styles[from] else blank
        }
    }

    /** Moves the rows [top]..[bottom] up by [count], or down when it is negative. */
    fun scroll(top: Int, bottom: Int, count: Int) {
        val steps = minOf(if (count < 0) -count else count, bottom - top + 1)
        repeat(steps) {
            if (count > 0) {
                rows.removeAt(top)
                rows.add(bottom, blankRow())
            } else {
                rows.removeAt(bottom)
                rows.add(top, blankRow())
            }
        }
    }

    fun clear() {
        for (row in 0 until height) rows[row] = blankRow()
    }

    fun snapshot(): List<ScreenRow> = rows.map { row ->
        ScreenRow(Array(columns) { shown(row, it) }, row.styles.copyOf())
    }

    private fun shown(row: GridRow, column: Int): String {
        val glyph = row.glyphs[column]
        return if (row.styles[column].isHidden && glyph.isNotEmpty()) BLANK else glyph
    }

    private companion object {
        /** Marks kept on one character: a technical safeguard, or a stream of marks would grow one cell for ever. */
        const val MAX_GLYPH_CHARS = 32
    }
}
