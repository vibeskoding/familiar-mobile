package com.vibeskoding.familiar.app.ui.approvals

import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import java.util.WeakHashMap

/** How many secure surfaces each window shows; the protection ends with the last one. Used on the main thread only. */
private val surfaces = WeakHashMap<Window, Int>()

/**
 * Protects the window while [content] is on the screen, whatever the setting says (SR-32, SR-36): no screenshot and no
 * picture in the list of recent apps, no overlay of another app, and no touch that went through a covering window.
 */
@Composable
internal fun SecureSurface(content: @Composable () -> Unit) {
    val window = LocalActivity.current?.window
    val view = LocalView.current
    DisposableEffect(window, view) {
        window?.let(::protect)
        val filtered = view.filterTouchesWhenObscured
        view.filterTouchesWhenObscured = true
        onDispose {
            view.filterTouchesWhenObscured = filtered
            window?.let(::release)
        }
    }
    content()
}

private fun protect(window: Window) {
    val shown = surfaces.getOrDefault(window, 0)
    surfaces[window] = shown + 1
    if (shown == 0) {
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        window.setHideOverlayWindows(true)
    }
}

private fun release(window: Window) {
    val left = surfaces.getOrDefault(window, 1) - 1
    if (left > 0) {
        surfaces[window] = left
    } else {
        surfaces.remove(window)
        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        window.setHideOverlayWindows(false)
    }
}
