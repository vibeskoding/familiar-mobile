package com.vibeskoding.familiar.ui.system.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import com.vibeskoding.familiar.core.layout.foldedDock
import com.vibeskoding.familiar.ui.system.theme.toComposeDp
import com.vibeskoding.familiar.ui.system.theme.toTokenDp

/** `FoldedDock` in pixels; [dock] is 0 when the dock stays above the fold. */
private data class DockPixels(val lowerHalf: Int, val dock: Int)

/**
 * [content] with a [dock] under it, such as a message box. On a phone that stands half folded on a table the content
 * ends at the fold and the dock begins below it (US-130.2); it then fills the lower half, so it may show more there.
 * While the keyboard needs the lower half, both stay above the fold.
 *
 * The pane must reach the bottom of the window: the feature says so with `Feature.hasDock`.
 */
@Composable
fun DockedColumn(modifier: Modifier = Modifier, dock: @Composable () -> Unit, content: @Composable () -> Unit) {
    val fold = dockPixels()
    Layout(listOf({ Box { content() } }, { Box { dock() } }), modifier.fillMaxSize()) { (upper, lower), constraints ->
        val height = constraints.maxHeight
        val across = Constraints(minWidth = constraints.maxWidth, maxWidth = constraints.maxWidth)
        val top = (height - (fold?.lowerHalf ?: 0)).coerceAtLeast(0)
        val isBelow = fold != null && fold.dock in 1..height
        val dockHeights = if (isBelow) across.fixedHeight(fold.dock) else across.copy(maxHeight = top)
        val docked = lower.first().measure(dockHeights)
        val contentHeight = if (isBelow) top else top - docked.height
        val shown = upper.first().measure(across.fixedHeight(contentHeight))
        layout(constraints.maxWidth, height) {
            shown.placeRelative(0, 0)
            docked.placeRelative(0, if (isBelow) height - docked.height else contentHeight)
        }
    }
}

private fun Constraints.fixedHeight(height: Int) = copy(minHeight = height, maxHeight = height)

@Composable
private fun dockPixels(): DockPixels? {
    val density = LocalDensity.current
    val covered = WindowInsets.safeDrawing.getBottom(density)
    val window = currentWindowShape()
    return with(density) {
        window.foldedDock(covered.toDp().toTokenDp())?.let {
            DockPixels(it.lowerHalf.toComposeDp().roundToPx(), it.dock?.toComposeDp()?.roundToPx() ?: 0)
        }
    }
}
