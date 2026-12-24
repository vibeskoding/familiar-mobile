package com.vibeskoding.familiar.core.layout

import com.vibeskoding.familiar.core.design.BarTokens
import com.vibeskoding.familiar.core.design.DensityDp
import com.vibeskoding.familiar.core.design.Dp

/** Which way a fold that separates the window runs. */
public enum class FoldAxis {
    /** Left and right halves, as in an open book. */
    Vertical,

    /** Upper and lower halves, as with a phone half folded on a table. */
    Horizontal,
}

/** From [start] to [end] along one axis of the window. */
public data class Span(val start: Dp, val end: Dp) {
    public val size: Dp get() = end - start
}

/** A fold or hinge that separates the window; nothing is drawn inside [hinge]. */
public data class Fold(val axis: FoldAxis, val hinge: Span)

/** A rectangle of the window. */
public data class Area(val across: Span, val down: Span)

/** Everything a layout depends on. [fold] is null while the window is flat, even on a foldable device. */
public data class WindowShape(val width: Dp, val height: Dp, val fold: Fold? = null) {
    /** The height of the bar above every pane (DEC-66). */
    public val appBar: DensityDp
        get() = if (height <= BarTokens.compactHeightMax) BarTokens.appBarCompactHeight else BarTokens.appBar

    /** The whole window. */
    public val area: Area get() = Area(Span(ZERO, width), Span(ZERO, height))

    /** Where a sheet, a dialog or a picker may stand: the right half of a book, the lower half on a table (DEC-103). */
    public val overlayArea: Area
        get() = when (fold?.axis) {
            null -> area
            FoldAxis.Vertical -> area.copy(across = Span(fold.hinge.end, width))
            FoldAxis.Horizontal -> area.copy(down = Span(fold.hinge.end, height))
        }

    private companion object {
        val ZERO = Dp.of(0)
    }
}
