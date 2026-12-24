package com.vibeskoding.familiar.core.terminal

private const val TAB_WIDTH = 8
private const val BACKSPACE = 0x08
private const val TAB = 0x09
private const val LINE_FEED = 0x0A
private const val FORM_FEED = 0x0C
private const val CARRIAGE_RETURN = 0x0D
private const val C1_FIRST = 0x80
private const val C1_LAST = 0x9F

private const val MODE_WRAP = 7
private const val MODE_CURSOR = 25
private const val MODE_FRAME = 2026
private val ALTERNATE_SCREENS = setOf(47, 1047, 1049)

/**
 * Draws the output of a terminal program into a grid that can be read, so that a key is only sent to a screen that is
 * known. It never answers the program: it has no way to write. It covers what full-screen programs use (cursor,
 * erase, insert, scroll regions, colours, alternate screen, wide characters) and ignores the rest.
 *
 * Not thread-safe: one reader feeds it. O(1) per byte, except that one function may touch the whole screen.
 */
public class ScreenEmulator(columns: Int, height: Int) {
    init {
        require(columns > 0 && height > 0) { "a screen has at least one cell" }
    }

    private val canvas = ScreenCanvas(columns, height)
    private val parser = VtParser(Drawing(canvas), maxStringBytes = 0)

    /** True while the program says that the frame is not complete; a screen read then may be half drawn. */
    public val isDrawing: Boolean get() = canvas.isInFrame

    public fun feed(bytes: ByteArray): Unit = parser.feed(bytes)

    /** A copy of the screen. O(cells). */
    public fun screen(): TerminalScreen = TerminalScreen(
        columns = canvas.columns,
        rows = canvas.grid.snapshot(),
        cursorRow = canvas.cursor.row,
        cursorColumn = canvas.cursor.column,
        isCursorVisible = canvas.isCursorShown,
    )
}

/** Applies the functions of the output to [canvas]. */
private class Drawing(private val canvas: ScreenCanvas) : VtHandler {
    private var lastGlyph = BLANK

    override fun print(codePoint: Int) {
        if (codePoint in C1_FIRST..C1_LAST) return
        val glyph = StringBuilder().appendCodePointOf(codePoint).toString()
        val width = cellWidth(codePoint)
        if (width == WIDTH_NONE) return canvas.join(glyph)
        lastGlyph = glyph
        canvas.write(glyph, width)
    }

    override fun control(code: Int) {
        val (row, column) = canvas.cursor
        when (code) {
            BACKSPACE -> canvas.moveTo(row, column - 1)
            TAB -> canvas.moveTo(row, (column / TAB_WIDTH + 1) * TAB_WIDTH)
            in LINE_FEED..FORM_FEED -> canvas.lineFeed()
            CARRIAGE_RETURN -> canvas.moveTo(row, 0)
        }
    }

    override fun escape(intermediates: String, final: Char) {
        if (intermediates.isNotEmpty()) return
        when (final) {
            '7' -> canvas.saveCursor()

            '8' -> canvas.restoreCursor()

            'D' -> canvas.lineFeed()

            'E' -> {
                canvas.moveTo(canvas.cursor.row, 0)
                canvas.lineFeed()
            }

            'M' -> canvas.reverseLineFeed()

            'c' -> canvas.reset()
        }
    }

    override fun sequence(sequence: ControlSequence) {
        if (sequence.intermediates.isNotEmpty()) return
        when (sequence.prefix) {
            null -> plain(sequence)
            '?' -> if (sequence.final == 'h' || sequence.final == 'l') modes(sequence.numbers(), sequence.final == 'h')
            else -> Unit
        }
    }

    private fun plain(sequence: ControlSequence) {
        val numbers = sequence.numbers()
        val count = maxOf(numbers.first() ?: 1, 1)
        when (sequence.final) {
            'm' -> canvas.grid.style = canvas.grid.style.after(sequence.parameters)
            'r' -> canvas.setRegion(count - 1, (numbers.getOrNull(1) ?: canvas.height) - 1)
            's' -> canvas.saveCursor()
            'u' -> canvas.restoreCursor()
            else -> if (!move(sequence.final, count, numbers)) edit(sequence.final, count, numbers.first() ?: 0)
        }
    }

    /** The functions that only move the cursor; false when [final] is not one. */
    private fun move(final: Char, count: Int, numbers: List<Int?>): Boolean {
        val (row, column) = canvas.cursor
        val bounds = if (row in canvas.region) canvas.region else 0 until canvas.height
        when (final) {
            'A' -> canvas.moveTo(maxOf(row - count, bounds.first), column)
            'B', 'e' -> canvas.moveTo(minOf(row + count, bounds.last), column)
            'C', 'a' -> canvas.moveTo(row, column + count)
            'D' -> canvas.moveTo(row, column - count)
            'E' -> canvas.moveTo(row + count, 0)
            'F' -> canvas.moveTo(row - count, 0)
            'G', '`' -> canvas.moveTo(row, count - 1)
            'd' -> canvas.moveTo(count - 1, column)
            'H', 'f' -> canvas.moveTo(count - 1, maxOf(numbers.getOrNull(1) ?: 1, 1) - 1)
            else -> return false
        }
        return true
    }

    /** The functions that change cells. */
    private fun edit(final: Char, count: Int, selector: Int) {
        val (row, column) = canvas.cursor
        when (final) {
            'J' -> eraseScreen(selector)
            'K' -> eraseLine(selector)
            'X' -> canvas.grid.erase(row, column, column + count)
            '@' -> canvas.grid.shift(row, column, count)
            'P' -> canvas.grid.shift(row, column, -count)
            'L' -> if (row in canvas.region) canvas.grid.scroll(row, canvas.region.last, -count)
            'M' -> if (row in canvas.region) canvas.grid.scroll(row, canvas.region.last, count)
            'S' -> canvas.scroll(count)
            'T' -> canvas.scroll(-count)
            'b' -> repeat(minOf(count, canvas.columns)) { canvas.write(lastGlyph, WIDTH_NARROW) }
        }
    }

    private fun eraseScreen(selector: Int) {
        when (selector) {
            0 -> {
                eraseLine(0)
                for (row in canvas.cursor.row + 1 until canvas.height) canvas.grid.erase(row, 0, canvas.columns)
            }

            1 -> {
                for (row in 0 until canvas.cursor.row) canvas.grid.erase(row, 0, canvas.columns)
                eraseLine(1)
            }

            2 -> canvas.grid.clear()
        }
    }

    private fun eraseLine(selector: Int) {
        when (selector) {
            0 -> canvas.grid.erase(canvas.cursor.row, canvas.cursor.column, canvas.columns)
            1 -> canvas.grid.erase(canvas.cursor.row, 0, canvas.cursor.column + 1)
            2 -> canvas.grid.erase(canvas.cursor.row, 0, canvas.columns)
        }
    }

    private fun modes(numbers: List<Int?>, isSet: Boolean) {
        for (mode in numbers) {
            when (mode) {
                MODE_WRAP -> canvas.wraps = isSet
                MODE_CURSOR -> canvas.isCursorShown = isSet
                MODE_FRAME -> canvas.isInFrame = isSet
                in ALTERNATE_SCREENS -> canvas.showAlternate(isSet)
            }
        }
    }

    override fun string(kind: StringKind, payload: ByteArray?): Unit = Unit
}
