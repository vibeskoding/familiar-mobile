package com.vibeskoding.familiar.app.ui.report

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.vibeskoding.familiar.app.presentation.report.ReportPicture
import com.vibeskoding.familiar.app.settings.R
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.report.Blackout
import com.vibeskoding.familiar.core.report.BlackoutBox
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp
import kotlin.math.roundToInt

/** The colour of the burned in pixels: a part of the picture, not a colour of the app. */
private val burned = Color.Black

/** The box that keys and the Remove button act on. */
internal class Selection(val index: Int, val select: (Int) -> Unit)

/** Where a picture stands in a canvas: drawn whole, in the middle, at [scale]. */
private class Placement(canvas: Size, val picture: ReportPicture) {
    val scale = minOf(canvas.width / picture.image.width, canvas.height / picture.image.height)
    private val origin = Offset(
        (canvas.width - picture.image.width * scale) / 2,
        (canvas.height - picture.image.height * scale) / 2,
    )
    val frame = Rect(origin, Size(picture.image.width * scale, picture.image.height * scale))

    fun onCanvas(box: BlackoutBox) = Rect(
        origin + Offset(box.left * scale, box.top * scale),
        Size(box.width * scale, box.height * scale),
    )

    fun drag(from: Offset, to: Offset): Blackout {
        val start = (from - origin) / scale
        val end = (to - origin) / scale
        return picture.blackout.drag(start.x.roundToInt(), start.y.roundToInt(), end.x.roundToInt(), end.y.roundToInt())
    }

    /** The box on top at [position], or -1. */
    fun boxAt(position: Offset): Int = picture.blackout.boxes.indexOfLast { onCanvas(it).contains(position) }
}

private class Drag(val from: Offset, val to: Offset)

/**
 * The picture with its boxes. A drag draws a box and a tap picks one; with a keyboard Enter adds one, the arrows move
 * it, Shift with the arrows resizes it and Delete removes it.
 */
@Composable
internal fun BlackoutCanvas(
    picture: ReportPicture,
    selection: Selection,
    onChange: (Blackout) -> Unit,
    modifier: Modifier = Modifier,
) {
    var drag by remember { mutableStateOf<Drag?>(null) }
    val shown by rememberUpdatedState(picture)
    val change by rememberUpdatedState(onChange)
    val chosen by rememberUpdatedState(selection)
    val outline = FamiliarTheme.palette.accent.focus.toColor()
    val line = SpacingTokens.s1.toComposeDp()
    val description = pluralStringResource(
        R.plurals.settings_report_boxes,
        picture.blackout.boxes.size,
        picture.fileName,
        picture.blackout.boxes.size,
    )
    Canvas(
        modifier.fillMaxWidth()
            .semantics { contentDescription = description }
            .onKeyEvent { onKey(it, shown.blackout, chosen, change) }
            .focusable()
            .pointerInput(picture.id) {
                detectTapGestures { chosen.select(Placement(size.asSize(), shown).boxAt(it)) }
            }
            .pointerInput(picture.id) {
                detectDragGestures(
                    onDragStart = { drag = Drag(it, it) },
                    onDrag = { event, _ -> drag = drag?.let { Drag(it.from, event.position) } },
                    onDragEnd = {
                        drag?.let { change(Placement(size.asSize(), shown).drag(it.from, it.to)) }
                        drag = null
                    },
                    onDragCancel = { drag = null },
                )
            },
    ) {
        val placement = Placement(size, picture)
        drawPicture(placement)
        picture.blackout.boxes.forEachIndexed { index, box ->
            val rect = placement.onCanvas(box)
            drawRect(burned, rect.topLeft, rect.size)
            if (index == selection.index) drawRect(outline, rect.topLeft, rect.size, style = Stroke(line.toPx()))
        }
        drag?.let {
            val pending = Rect(it.from, it.to)
            drawRect(outline, pending.topLeft, pending.size, style = Stroke(line.toPx()))
        }
    }
}

private fun IntSize.asSize() = Size(width.toFloat(), height.toFloat())

private fun DrawScope.drawPicture(placement: Placement) {
    drawImage(
        image = placement.picture.image,
        dstOffset = IntOffset(placement.frame.left.roundToInt(), placement.frame.top.roundToInt()),
        dstSize = IntSize(placement.frame.width.roundToInt(), placement.frame.height.roundToInt()),
    )
}

/** Does what [event] asks for; false leaves the key to whoever else wants it, such as the move of the focus. */
private fun onKey(event: KeyEvent, blackout: Blackout, selection: Selection, change: (Blackout) -> Unit): Boolean {
    val next = if (event.type == KeyEventType.KeyDown) afterKey(event, blackout, selection.index) else null
    next?.let(change)
    return next != null && (next != blackout || event.key == Key.Enter)
}

private fun afterKey(event: KeyEvent, blackout: Blackout, index: Int): Blackout? {
    val step = blackout.step
    val isResize = event.isShiftPressed
    return when (event.key) {
        Key.Enter, Key.NumPadEnter -> blackout.addCentred()
        Key.Delete, Key.Backspace -> blackout.remove(index)
        Key.DirectionLeft -> blackout.nudge(index, isResize, -step, 0)
        Key.DirectionRight -> blackout.nudge(index, isResize, step, 0)
        Key.DirectionUp -> blackout.nudge(index, isResize, 0, -step)
        Key.DirectionDown -> blackout.nudge(index, isResize, 0, step)
        else -> null
    }
}

private fun Blackout.nudge(index: Int, isResize: Boolean, right: Int, down: Int): Blackout =
    if (isResize) resize(index, right, down) else move(index, right, down)
