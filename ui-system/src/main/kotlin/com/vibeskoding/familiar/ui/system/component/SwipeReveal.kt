package com.vibeskoding.familiar.ui.system.component

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import com.vibeskoding.familiar.core.design.ControlTokens
import com.vibeskoding.familiar.ui.system.theme.toComposeDp
import kotlin.math.roundToInt

/**
 * [content], one row, with [actions] behind its end (US-142.1). A swipe towards the start shows them as icons and runs
 * nothing, however far it goes; a resting pointer shows them too. The menu of the row holds the same actions, which is
 * the way for a keyboard and a screen reader (UX-30). With no action it is [content] alone.
 */
@Composable
fun SwipeReveal(actions: List<RowAction>, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    if (actions.isEmpty()) {
        Box(modifier) { content() }
        return
    }
    val button = ControlTokens.hitTouch.toComposeDp()
    val full = with(LocalDensity.current) { (button * actions.size).toPx() }
    val towardsStart = if (LocalLayoutDirection.current == LayoutDirection.Rtl) 1f else -1f
    var dragged by remember(actions.size) { mutableFloatStateOf(0f) }
    val pointer = remember { MutableInteractionSource() }
    val hovered by pointer.collectIsHoveredAsState()
    val shown = if (hovered) full else dragged
    val drag = rememberDraggableState { delta -> dragged = (dragged + delta * towardsStart).coerceIn(0f, full) }
    Box(
        modifier
            .clipToBounds()
            .hoverable(pointer)
            .draggable(
                state = drag,
                orientation = Orientation.Horizontal,
                onDragStopped = { dragged = if (dragged > full / 2) full else 0f },
            ),
    ) {
        Box(Modifier.offset { IntOffset(-shown.roundToInt(), 0) }) { content() }
        if (shown > 0f) {
            Box(Modifier.matchParentSize(), contentAlignment = Alignment.CenterEnd) {
                val visible = with(LocalDensity.current) { shown.toDp() }
                Row(
                    modifier = Modifier
                        .width(visible)
                        .fillMaxHeight()
                        .clipToBounds()
                        .wrapContentWidth(Alignment.Start, unbounded = true),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    actions.forEach { row ->
                        Box(Modifier.width(button), contentAlignment = Alignment.Center) {
                            IconAction(
                                action = row.action,
                                label = row.label,
                                onClick = {
                                    dragged = 0f
                                    row.onClick()
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
