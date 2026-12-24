package com.vibeskoding.familiar.ui.system.render

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import com.vibeskoding.familiar.core.design.Dp
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.render.ColumnAlignment
import com.vibeskoding.familiar.core.render.MarkdownBlock
import com.vibeskoding.familiar.core.render.RichLine
import com.vibeskoding.familiar.core.render.commaSeparated
import com.vibeskoding.familiar.core.render.htmlOf
import com.vibeskoding.familiar.core.render.tabSeparated
import com.vibeskoding.familiar.core.render.tableMarkdown
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.MenuEntry
import com.vibeskoding.familiar.ui.system.component.MoreActions
import com.vibeskoding.familiar.ui.system.icons.UiAction
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** A table with more rows shows this many and the rest when asked (US-021.6). */
private const val FIRST_ROWS = 50

/** A cell is 4 to 18 rem wide; longer text wraps (US-021.6). */
private val narrowestCell = Dp.of(64)
private val widestCell = Dp.of(288)

private const val TABULAR_NUMERALS = "tnum"

/** A table under a line that says its size and copies it. Only the table itself scrolls sideways. */
@Composable
internal fun TableView(table: MarkdownBlock.Table, onLink: (String) -> Unit, modifier: Modifier = Modifier) {
    val copier = rememberCopier()
    var isWhole by rememberSaveable { mutableStateOf(false) }
    val rows = if (isWhole) table.rows else table.rows.take(FIRST_ROWS)
    val size = stringResource(
        R.string.render_table_size,
        pluralStringResource(R.plurals.render_columns, table.header.size, table.header.size),
        pluralStringResource(R.plurals.render_rows, table.rows.size, table.rows.size),
    )
    val name = stringResource(R.string.render_table_name, size)
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val muted = FamiliarTheme.palette.surface.foregroundMuted
            FamiliarText(size, Modifier.weight(1f), TextRole.Meta, muted, maxLines = 1)
            CopyButton(copier, stringResource(R.string.render_copy_table)) {
                Copied(tabSeparated(table), htmlOf(listOf(table)))
            }
            MoreActions(
                listOf(
                    MenuEntry(
                        UiAction.Copy,
                        stringResource(R.string.render_copy_markdown),
                        { copier.copy(Copied(tableMarkdown(table))) },
                    ),
                    MenuEntry(
                        UiAction.Copy,
                        stringResource(R.string.render_copy_plain),
                        { copier.copy(Copied(tabSeparated(table))) },
                    ),
                    MenuEntry(
                        UiAction.Copy,
                        stringResource(R.string.render_copy_csv),
                        { copier.copy(Copied(commaSeparated(table))) },
                    ),
                ),
            )
        }
        Box(Modifier.semantics { contentDescription = name }.horizontalScroll(rememberScrollState())) {
            Grid(table, rows, onLink)
        }
        if (rows.size < table.rows.size) {
            val label = pluralStringResource(R.plurals.render_all_rows, table.rows.size, table.rows.size)
            FamiliarButton(label, { isWhole = true })
        }
    }
}

/**
 * The header and [rows]. Every column is as wide as its widest cell within the limits, and a line stands under every
 * row but the last. Each cell is measured twice: O(cells).
 */
@Composable
private fun Grid(table: MarkdownBlock.Table, rows: List<List<RichLine>>, onLink: (String) -> Unit) {
    val columns = table.header.size
    Layout(
        contents = listOf(
            {
                (listOf(table.header) + rows).forEachIndexed { index, row ->
                    repeat(columns) { column ->
                        Cell(row.getOrNull(column) ?: NO_TEXT, table.alignments[column], onLink, isHeader = index == 0)
                    }
                }
            },
            { repeat(rows.size) { Box(Modifier.background(FamiliarTheme.palette.surface.border.toColor())) } },
        ),
    ) { (cells, lines), _ ->
        val limits = narrowestCell.toComposeDp().roundToPx()..widestCell.toComposeDp().roundToPx()
        val widths = columnWidths(cells, columns, limits)
        val placed = cells.mapIndexed { index, cell -> cell.measure(Constraints.fixedWidth(widths[index % columns])) }
        val grid = placed.chunked(columns)
        val heights = grid.map { row -> row.maxOf(Placeable::height) }
        val line = hairline().roundToPx().coerceAtLeast(1)
        val rules = lines.map { it.measure(Constraints.fixed(widths.sum(), line)) }
        layout(widths.sum(), heights.sum() + line * rules.size) {
            var top = 0
            grid.forEachIndexed { row, rowCells ->
                var left = 0
                rowCells.forEachIndexed { column, cell ->
                    cell.placeRelative(left, top)
                    left += widths[column]
                }
                top += heights[row]
                rules.getOrNull(row)?.placeRelative(0, top)
                top += line
            }
        }
    }
}

private val NO_TEXT = RichLine("")

private fun columnWidths(cells: List<Measurable>, columns: Int, limits: IntRange): IntArray {
    val widths = IntArray(columns) { limits.first }
    cells.forEachIndexed { index, cell ->
        val wanted = cell.maxIntrinsicWidth(Constraints.Infinity).coerceIn(limits)
        widths[index % columns] = maxOf(widths[index % columns], wanted)
    }
    return widths
}

@Composable
private fun Cell(line: RichLine, alignment: ColumnAlignment, onLink: (String) -> Unit, isHeader: Boolean) {
    val style = bodyStyle().copy(
        fontWeight = if (isHeader) FontWeight.SemiBold else FontWeight.Normal,
        fontFeatureSettings = TABULAR_NUMERALS.takeIf { alignment == ColumnAlignment.End },
        textAlign = when (alignment) {
            ColumnAlignment.Start -> TextAlign.Start
            ColumnAlignment.Centre -> TextAlign.Center
            ColumnAlignment.End -> TextAlign.End
        },
    )
    val inset = Modifier.padding(SpacingTokens.linePad.toComposeDp(), SpacingTokens.s1.toComposeDp())
    RichLineText(line, onLink, inset, style)
}
