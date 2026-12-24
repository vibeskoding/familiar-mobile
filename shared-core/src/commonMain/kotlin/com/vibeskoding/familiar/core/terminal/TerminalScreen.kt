package com.vibeskoding.familiar.core.terminal

/** What the colour of a character says about it on the computer's screen. */
public enum class CellTone {
    /** The terminal's own text colour, or plain black or white. */
    Text,

    /** Secondary text. */
    Grey,

    Colour,
}

private val PLAIN_PALETTE = setOf(0, 15)
private val GREY_PALETTE = setOf(7, 8)

/** The grey ramp of the 256 colours. */
private val GREY_RAMP = 232..255
private const val MAX_GREY_SPREAD = 8
private const val WHITE_FROM = 0xE0
private const val BLACK_TO = 0x20

/** Dimmed text is secondary text, whatever its colour. */
internal fun toneOf(style: CellStyle): CellTone = if (style.isDim) CellTone.Grey else toneOf(style.foreground)

private fun toneOf(colour: CellColour): CellTone = when (colour) {
    CellColour.Default -> CellTone.Text

    is CellColour.Palette -> when (colour.index) {
        in PLAIN_PALETTE -> CellTone.Text
        in GREY_PALETTE, in GREY_RAMP -> CellTone.Grey
        else -> CellTone.Colour
    }

    is CellColour.Rgb -> {
        val parts = listOf(colour.red, colour.green, colour.blue)
        when {
            parts.max() - parts.min() > MAX_GREY_SPREAD -> CellTone.Colour
            colour.red >= WHITE_FROM || colour.red <= BLACK_TO -> CellTone.Text
            else -> CellTone.Grey
        }
    }
}

/** One row of the visible screen. The second column of a wide character is empty; hidden characters are blanks. */
public class ScreenRow internal constructor(private val glyphs: Array<String>, private val styles: Array<CellStyle>) {
    /** The row's text without blanks at its end. */
    public val text: String = text(0, glyphs.size)

    /** The columns before the first character that is not a blank. */
    public val indent: Int = text.length - text.trimStart().length

    /** The character drawn in [column], a blank where nothing is, or nothing beside a wide one and past the edge. */
    public fun glyph(column: Int): String = glyphs.getOrNull(column).orEmpty()

    /** The text of the columns [from] until [to], without blanks at its end. O(columns). */
    public fun text(from: Int, to: Int): String =
        (from until minOf(to, glyphs.size)).joinToString("") { glyphs[it] }.trimEnd()

    public fun tone(column: Int): CellTone = toneOf(styles.getOrElse(column) { CellStyle.PLAIN })

    /** The first [columns] of the row. */
    internal fun first(columns: Int): ScreenRow =
        ScreenRow(glyphs.copyOfRange(0, columns), styles.copyOfRange(0, columns))

    /** True when [column] is drawn on another colour than the terminal's own. */
    public fun hasBackground(column: Int): Boolean =
        styles.getOrElse(column) { CellStyle.PLAIN }.let { it.isInverse || it.background != CellColour.Default }
}

/** A copy of what a terminal shows at one moment: the drawn grid only, never the raw output or what scrolled away. */
public class TerminalScreen internal constructor(
    public val columns: Int,
    public val rows: List<ScreenRow>,
    public val cursorRow: Int,
    public val cursorColumn: Int,
    public val isCursorVisible: Boolean,
) {
    /**
     * This screen without [column] and what stands right of it in the first [rowCount] rows. It is as wide as its last
     * row then is. O(cells).
     */
    public fun leftOf(column: Int, rowCount: Int): TerminalScreen {
        require(column in 1 until columns && rowCount in 0..rows.size) { "outside of the screen" }
        val left = rows.mapIndexed { index, row -> if (index < rowCount) row.first(column) else row }
        val width = if (rowCount == rows.size) column else columns
        return TerminalScreen(width, left, cursorRow, cursorColumn, isCursorVisible)
    }
}
