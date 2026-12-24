package com.vibeskoding.familiar.ui.system.component

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.PopupPositionProvider

/**
 * Puts a menu below its anchor with their end edges aligned; above it when there is no room below. The menu never
 * leaves the window, unless it is larger than the window: then its start and top stay visible.
 */
internal object BesideAnchor : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val wantedX = when (layoutDirection) {
            LayoutDirection.Ltr -> anchorBounds.right - popupContentSize.width
            LayoutDirection.Rtl -> anchorBounds.left
        }
        val above = anchorBounds.top - popupContentSize.height
        val fitsBelow = anchorBounds.bottom + popupContentSize.height <= windowSize.height
        val wantedY = if (fitsBelow || above < 0) anchorBounds.bottom else above
        return IntOffset(
            x = inside(wantedX, windowSize.width - popupContentSize.width),
            y = inside(wantedY, windowSize.height - popupContentSize.height),
        )
    }

    private fun inside(wanted: Int, last: Int): Int = wanted.coerceIn(0, last.coerceAtLeast(0))
}
