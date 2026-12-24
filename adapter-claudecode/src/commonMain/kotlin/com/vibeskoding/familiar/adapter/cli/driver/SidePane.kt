package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.core.terminal.TerminalScreen

/** The button that closes the pane ends the first row of the screen. */
private const val PANE_CLOSE = "✕"
private const val PANE_BORDER = "│"

/** The rows at the top that the pane's own header fills. */
private const val HEADER_ROWS = 4

/** The fewest columns on either side of the border; the pane has 40 to 90 on screens of 110 to 500 columns. */
private const val MIN_SIDE = 30

/** What a rule over the whole screen is drawn with: the one of the message box, or of the screen of a command. */
private val SPANNING = setOf("─", "▔")

/**
 * The screen as it is without the pane with the changes of a file, which the CLI opens beside the conversation by
 * itself from 110 columns on (seen on 2.1.348 and 2.1.357, DEC-235). The pane shows the content of a file, so nothing
 * right of its border may be read as a dialog or as the message box.
 *
 * The pane stands beside the rows from the top to the first rule over the whole screen, or to the last row. Only a
 * column that is a border in every one of them is the border, and of several the leftmost, so the file cannot move it;
 * neither can the conversation, whose message box and dialogs are drawn up to the border. When no column is one, the
 * screen stays whole, and a box or a dialog beside the pane is then not recognised. O(borders of the header x rows).
 */
internal fun TerminalScreen.withoutSidePane(): TerminalScreen =
    sidePane()?.let { leftOf(it.border, it.rowCount) } ?: this

/** True when the pane's close button shows, whether or not its border was found. */
internal fun TerminalScreen.hasSidePaneButton(): Boolean = rows.first().text.endsWith(PANE_CLOSE)

/** Where the pane stands: the column of its [border], beside the first [rowCount] rows. */
internal data class SidePane(val border: Int, val rowCount: Int)

/** The pane on this screen, or null when there is none or no column is its border. */
internal fun TerminalScreen.sidePane(): SidePane? {
    if (!hasSidePaneButton()) return null
    val beside = rows.indices.firstOrNull(::isSpanned) ?: rows.size
    val header = 0 until minOf(HEADER_ROWS, beside)
    val border = (MIN_SIDE..columns - MIN_SIDE)
        .filter { column -> header.any { isBorder(it, column) } }
        .firstOrNull { column -> (0 until beside).all { isBorder(it, column) } }
    return border?.let { SidePane(it, beside) }
}

private fun TerminalScreen.isBorder(row: Int, column: Int) = rows[row].glyph(column) == PANE_BORDER

/** True for a rule from the first to the last column; a row beside the pane holds the border and never is one. */
private fun TerminalScreen.isSpanned(row: Int): Boolean {
    val first = rows[row].glyph(0)
    return first in SPANNING && rows[row].glyph(columns - 1) == first && PANE_BORDER !in rows[row].text
}
