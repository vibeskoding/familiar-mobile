package com.vibeskoding.familiar.ui.system.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import com.vibeskoding.familiar.core.layout.Fold
import com.vibeskoding.familiar.core.layout.WidthClass
import com.vibeskoding.familiar.core.layout.WindowShape
import com.vibeskoding.familiar.ui.system.theme.toTokenDp

/** The fold that separates the window now, or null; the activity provides it from the window's layout information. */
val LocalFold = compositionLocalOf<Fold?> { null }

/** The size and fold of the current window; it changes with a fold, a resize or a rotation. */
@Composable
fun currentWindowShape(): WindowShape {
    val pixels = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current
    val fold = LocalFold.current
    return remember(pixels, density, fold) {
        with(density) { WindowShape(pixels.width.toDp().toTokenDp(), pixels.height.toDp().toTokenDp(), fold) }
    }
}

/** The width class of the current window. */
@Composable
fun currentWidthClass(): WidthClass = WidthClass.of(currentWindowShape().width)
