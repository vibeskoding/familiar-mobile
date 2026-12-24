package com.vibeskoding.familiar.app.ui.approvals

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import com.vibeskoding.familiar.core.approval.TapGuard

/** Knows when a press began and when the card last moved, and drops a press that cannot be meant for it (DEC-194). */
@Stable
internal class PressGate(private val now: () -> Long) {
    private val guard = TapGuard(now())
    private var beganAt: Long? = null
    private var top = Float.NaN

    /** True after a dropped press, until the next one counts. */
    var dropped by mutableStateOf(false)
        private set

    fun began(atMillis: Long) {
        beganAt = atMillis
    }

    fun moved() = guard.cardsMoved(now())

    fun placedAt(y: Float) {
        if (y != top) moved()
        top = y
    }

    /** A press without a finger, from a key or a screen reader, begins when it arrives. */
    fun pass(action: () -> Unit) {
        val accepted = guard.accepts(beganAt ?: now())
        beganAt = null
        dropped = !accepted
        if (accepted) action()
    }
}

/** Sees every touch before the buttons do. A key that is held down repeats itself and presses nothing. */
internal fun Modifier.watchPresses(press: PressGate): Modifier = this
    .onGloballyPositioned { press.placedAt(it.positionInRoot().y) }
    .onPreviewKeyEvent { it.nativeKeyEvent.repeatCount > 0 }
    .pointerInput(press) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type == PointerEventType.Press) press.began(event.changes.first().uptimeMillis)
            }
        }
    }
