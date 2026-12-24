package com.vibeskoding.familiar.ui.system.component

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Runs [action] on a right click, which must open the same menu as a long press (US-132.2). Put it before the
 * modifier that handles clicks: the click is used up here, so it never also opens the element.
 */
@Composable
fun Modifier.onRightClick(action: () -> Unit): Modifier {
    val latest by rememberUpdatedState(action)
    return pointerInput(Unit) {
        awaitEachGesture {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                event.changes.forEach { it.consume() }
                latest()
            }
        }
    }
}
