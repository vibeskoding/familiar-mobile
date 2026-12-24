package com.vibeskoding.familiar.core.layout

import com.vibeskoding.familiar.core.design.Dp
import com.vibeskoding.familiar.core.design.PaneTokens

/**
 * How a pane that reaches the bottom of the window uses a fold on a table (US-130.2, DEC-83). [lowerHalf] is what lies
 * below the upper edge of the hinge, and [dock] the height for controls at the bottom of it, or null when there is no
 * room for them, as while the keyboard is open; then the controls stay above the fold.
 */
public data class FoldedDock(val lowerHalf: Dp, val dock: Dp?)

/** The [FoldedDock] while [covered] at the bottom belongs to the keyboard or a system bar; null without such a fold. */
public fun WindowShape.foldedDock(covered: Dp): FoldedDock? {
    val hinge = fold?.takeIf { it.axis == FoldAxis.Horizontal }?.hinge ?: return null
    val bottom = height - covered
    val room = bottom - hinge.end - PaneTokens.dockGap
    return FoldedDock(
        lowerHalf = maxOf(bottom - hinge.start, Dp.of(0)),
        dock = room.takeIf { it >= PaneTokens.dockMin },
    )
}
