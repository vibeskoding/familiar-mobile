package com.vibeskoding.familiar.app

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowLayoutInfo
import com.vibeskoding.familiar.core.layout.Fold
import com.vibeskoding.familiar.core.layout.FoldAxis
import com.vibeskoding.familiar.core.layout.Span
import com.vibeskoding.familiar.ui.system.theme.toTokenDp

/** Where a window is measured: its density, the reading direction and its width in pixels. */
internal data class WindowMeasure(val density: Density, val direction: LayoutDirection, val widthPixels: Int)

/** The fold that splits the window: half open, or a hinge between two displays. A flat fold matters to no layout. */
internal fun separatingFold(layout: WindowLayoutInfo, window: WindowMeasure): Fold? = layout.displayFeatures
    .filterIsInstance<FoldingFeature>()
    .firstOrNull { it.isSeparating }
    ?.let {
        if (it.orientation == FoldingFeature.Orientation.VERTICAL) {
            verticalFold(it.bounds.left, it.bounds.right, window)
        } else {
            Fold(FoldAxis.Horizontal, window.span(it.bounds.top, it.bounds.bottom))
        }
    }

/** Panes are placed from the side where reading starts, so a vertical hinge is measured from there too. */
internal fun verticalFold(left: Int, right: Int, window: WindowMeasure): Fold = when (window.direction) {
    LayoutDirection.Ltr -> Fold(FoldAxis.Vertical, window.span(left, right))
    LayoutDirection.Rtl -> Fold(FoldAxis.Vertical, window.span(window.widthPixels - right, window.widthPixels - left))
}

private fun WindowMeasure.span(start: Int, end: Int) =
    with(density) { Span(start.toDp().toTokenDp(), end.toDp().toTokenDp()) }
