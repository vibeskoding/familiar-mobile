package com.vibeskoding.familiar.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.vibeskoding.familiar.core.design.PaneTokens
import com.vibeskoding.familiar.core.design.WindowTokens
import com.vibeskoding.familiar.ui.system.R
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** Which way a fold that separates the window runs. */
enum class FoldAxis {
    /** Left and right halves, as in an open book. */
    Vertical,

    /** Upper and lower halves, as with a phone half folded on a table. */
    Horizontal,
}

/** A fold or hinge that separates the window, from [start] to [end] in pixels along the split. */
@Immutable
data class Fold(val axis: FoldAxis, val start: Int, val end: Int)

/**
 * Lays out the session [list] and the [main] pane by the window's width, never by the kind of device (CLAUDE.md
 * section 8). From 840 dp, or across a vertical fold, both show side by side and the divider sits on the fold. Below
 * that the main pane replaces the list. With a horizontal fold everything stays in the upper half, off the hinge.
 */
@Composable
fun AdaptivePanes(fold: Fold?, list: (@Composable () -> Unit)?, main: (@Composable () -> Unit)?) {
    BoxWithConstraints(Modifier.fillMaxSize(), Alignment.TopStart) {
        val density = LocalDensity.current
        val wide = maxWidth >= WindowTokens.expandedMin.toComposeDp()
        val book = fold?.takeIf { it.axis == FoldAxis.Vertical }
        val table = fold?.takeIf { it.axis == FoldAxis.Horizontal }
        val area = if (table == null) {
            Modifier.fillMaxSize()
        } else {
            Modifier.fillMaxSize().height(with(density) { table.start.toDp() })
        }
        Box(area) {
            if (list != null && (book != null || wide)) {
                val listWidth = book?.let { with(density) { it.start.toDp() } } ?: PaneTokens.sidebar.toComposeDp()
                val gap = book?.let { with(density) { (it.end - it.start).toDp() } } ?: Dp.Hairline
                SideBySide(listWidth, gap, list, main ?: { NothingSelected() })
            } else {
                Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) { (main ?: list)?.invoke() }
            }
        }
    }
}

@Composable
private fun SideBySide(listWidth: Dp, gap: Dp, list: @Composable () -> Unit, main: @Composable () -> Unit) {
    val surface = FamiliarTheme.palette.surface
    val insets = WindowInsets.safeDrawing
    val upright = WindowInsetsSides.Vertical
    Row(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .width(listWidth)
                .fillMaxHeight()
                .background(surface.sidebar.toColor())
                .windowInsetsPadding(insets.only(upright + WindowInsetsSides.Start)),
        ) { list() }
        Spacer(Modifier.width(gap).fillMaxHeight().background(surface.border.toColor()))
        Box(Modifier.weight(1f).windowInsetsPadding(insets.only(upright + WindowInsetsSides.End))) { main() }
    }
}

@Composable
private fun NothingSelected() {
    Box(Modifier.fillMaxSize(), Alignment.Center) {
        FamiliarText(
            text = stringResource(R.string.reading_only),
            colour = FamiliarTheme.palette.surface.foregroundMuted,
        )
    }
}
