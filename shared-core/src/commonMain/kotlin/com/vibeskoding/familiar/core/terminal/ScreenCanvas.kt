package com.vibeskoding.familiar.core.terminal

/** The place of the cursor; [isWrapPending] is set after the last column was written. */
internal data class Cursor(val row: Int = 0, val column: Int = 0, val isWrapPending: Boolean = false)

/** The two screens of a terminal, its cursor and its scroll region. The cursor never leaves the grid. */
internal class ScreenCanvas(val columns: Int, val height: Int) {
    private val primary = ScreenGrid(columns, height)
    var grid = primary
        private set
    var cursor = Cursor()
        private set
    var region = 0 until height
        private set
    var wraps = true
    var isCursorShown = true
    var isInFrame = false
    private var saved = Cursor()

    fun write(glyph: String, width: Int) {
        val lacksRoom = cursor.isWrapPending || cursor.column + width > columns
        if (lacksRoom && wraps) {
            cursor = Cursor(cursor.row)
            lineFeed()
        }
        val column = minOf(cursor.column, maxOf(columns - width, 0))
        grid.put(cursor.row, column, glyph, width)
        val next = column + width
        cursor = Cursor(cursor.row, minOf(next, columns - 1), isWrapPending = next >= columns)
    }

    /** Adds a combining [mark] to the last written character. */
    fun join(mark: String) =
        grid.join(cursor.row, if (cursor.isWrapPending) cursor.column else maxOf(cursor.column - 1, 0), mark)

    fun moveTo(row: Int, column: Int) {
        cursor = Cursor(row.coerceIn(0, height - 1), column.coerceIn(0, columns - 1))
    }

    fun lineFeed() = if (cursor.row == region.last) scroll(1) else moveTo(cursor.row + 1, cursor.column)

    fun reverseLineFeed() = if (cursor.row == region.first) scroll(-1) else moveTo(cursor.row - 1, cursor.column)

    fun scroll(count: Int) = grid.scroll(region.first, region.last, count)

    fun saveCursor() {
        saved = cursor
    }

    fun restoreCursor() {
        cursor = saved
    }

    fun setRegion(top: Int, bottom: Int) {
        val last = minOf(bottom, height - 1)
        if (top >= last) return
        region = top..last
        moveTo(0, 0)
    }

    /** Shows the first screen, or a new and empty second one. */
    fun showAlternate(isShown: Boolean) {
        if (isShown == (grid !== primary)) return
        val style = grid.style
        if (isShown) saveCursor() else restoreCursor()
        grid = if (isShown) ScreenGrid(columns, height) else primary
        grid.style = style
    }

    fun reset() {
        grid = primary
        grid.style = CellStyle.PLAIN
        grid.clear()
        cursor = Cursor()
        saved = cursor
        region = 0 until height
        wraps = true
        isCursorShown = true
        isInFrame = false
    }
}
