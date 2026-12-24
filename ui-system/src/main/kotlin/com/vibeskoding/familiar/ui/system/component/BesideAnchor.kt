package com.vibeskoding.familiar.ui.system.component

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.PopupPositionProvider
import com.vibeskoding.familiar.core.layout.FoldAxis

/** A separating hinge in pixels, measured like `Fold`: from the side where reading starts, or from the top. */
internal data class HingePixels(val axis: FoldAxis, val start: Int, val end: Int)

/**
 * Puts a menu below its anchor with their end edges aligned; above it when there is no room below. The menu stays in
 * the window and, when the window is folded, in the half of its anchor. One that is larger than its place keeps its
 * start and top visible.
 */
internal data class BesideAnchor(private val hinge: HingePixels?) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val place = placeOf(anchorBounds, windowSize, layoutDirection)
        val wantedX = when (layoutDirection) {
            LayoutDirection.Ltr -> anchorBounds.right - popupContentSize.width
            LayoutDirection.Rtl -> anchorBounds.left
        }
        val above = anchorBounds.top - popupContentSize.height
        val fitsBelow = anchorBounds.bottom + popupContentSize.height <= place.bottom
        val wantedY = if (fitsBelow || above < place.top) anchorBounds.bottom else above
        return IntOffset(
            x = inside(wantedX, place.left, place.right - popupContentSize.width),
            y = inside(wantedY, place.top, place.bottom - popupContentSize.height),
        )
    }

    /** The window, or the half of it that holds the middle of [anchor]. */
    private fun placeOf(anchor: IntRect, window: IntSize, direction: LayoutDirection): IntRect {
        val whole = IntRect(0, 0, window.width, window.height)
        return when (hinge?.axis) {
            null -> whole

            FoldAxis.Horizontal ->
                if (anchor.center.y < hinge.start) whole.copy(bottom = hinge.start) else whole.copy(top = hinge.end)

            FoldAxis.Vertical -> {
                val isLtr = direction == LayoutDirection.Ltr
                val left = if (isLtr) hinge.start else window.width - hinge.end
                val right = if (isLtr) hinge.end else window.width - hinge.start
                if (anchor.center.x < left) whole.copy(right = left) else whole.copy(left = right)
            }
        }
    }

    private fun inside(wanted: Int, first: Int, last: Int): Int = wanted.coerceIn(first, last.coerceAtLeast(first))
}
