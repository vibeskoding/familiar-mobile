package com.vibeskoding.familiar.ui.system.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import com.vibeskoding.familiar.core.design.RowTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp
import kotlin.math.roundToInt

/**
 * A choice among [count] values at equal distances, [count] at least 2, by touch, the arrow keys and a screen reader.
 * The whole width is the track, so every value is in view at any width. [index] is where the thumb stands.
 */
@Composable
fun StepSlider(count: Int, index: Int, onIndex: (Int) -> Unit, texts: SliderTexts, modifier: Modifier = Modifier) {
    val palette = FamiliarTheme.palette
    val interaction = remember { MutableInteractionSource() }
    val isMirrored = LocalLayoutDirection.current == LayoutDirection.Rtl
    val current by rememberUpdatedState(index)
    val report by rememberUpdatedState(onIndex)
    val pick = { next: Int ->
        val to = next.coerceIn(0, count - 1)
        if (to != current) report(to)
    }
    val inset = SpacingTokens.s3.toComposeDp()
    val line = SpacingTokens.s1.toComposeDp()
    val rest = palette.surface.foregroundMuted.toColor()
    val chosen = palette.accent.accent.toColor()
    Canvas(
        modifier
            .fillMaxWidth()
            .height(RowTokens.cardOption.toComposeDp())
            .focusEdge(interaction)
            .onKeyEvent { event ->
                val move = moveOf(event, isMirrored)
                if (move != 0) pick(current + move)
                move != 0
            }
            .focusable(interactionSource = interaction)
            .pointerInput(count, isMirrored) {
                val track = Track(size.width.toFloat(), inset.toPx(), count, isMirrored)
                detectTapGestures { pick(track.stepAt(it.x)) }
            }
            .pointerInput(count, isMirrored) {
                val track = Track(size.width.toFloat(), inset.toPx(), count, isMirrored)
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    pick(track.stepAt(change.position.x))
                }
            }
            .semantics {
                contentDescription = texts.name
                stateDescription = texts.value
                progressBarRangeInfo = ProgressBarRangeInfo(index.toFloat(), 0f..(count - 1).toFloat(), count - 2)
                setProgress { target ->
                    pick(target.roundToInt())
                    true
                }
            },
    ) {
        val track = Track(size.width, inset.toPx(), count, isMirrored)
        val width = line.toPx()
        fun at(step: Int) = Offset(track.xOf(step), center.y)
        drawLine(rest, at(0), at(count - 1), width, StrokeCap.Round)
        drawLine(chosen, at(0), at(index), width, StrokeCap.Round)
        repeat(count) { drawCircle(if (it <= index) chosen else rest, radius = width, center = at(it)) }
        drawCircle(chosen, radius = track.inset, center = at(index))
    }
}

/** How many steps an arrow key moves: one toward its side, mirrored in a language written right to left. */
private fun moveOf(event: KeyEvent, isMirrored: Boolean): Int {
    if (event.type != KeyEventType.KeyDown) return 0
    val towardRight = when (event.key) {
        Key.DirectionRight -> 1
        Key.DirectionLeft -> -1
        else -> 0
    }
    return if (isMirrored) -towardRight else towardRight
}

/** The places of the [count] values on a slider of [width] whose first and last lie [inset] inside it. */
private class Track(width: Float, val inset: Float, private val count: Int, private val isMirrored: Boolean) {
    private val span = width - 2 * inset

    fun xOf(step: Int): Float = inset + span * mirrored(step) / (count - 1)

    /** The value nearest to [x]; a place past an end gives that end. */
    fun stepAt(x: Float): Int = mirrored(((x - inset) / span * (count - 1)).roundToInt().coerceIn(0, count - 1))

    private fun mirrored(step: Int) = if (isMirrored) count - 1 - step else step
}
