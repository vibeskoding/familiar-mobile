package com.vibeskoding.familiar.ui.system.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import com.vibeskoding.familiar.core.layout.WidthClass
import com.vibeskoding.familiar.ui.system.theme.toTokenDp

/** The width class of the current window; it changes with a fold, a resize or a rotation. */
@Composable
fun currentWidthClass(): WidthClass {
    val pixels = LocalWindowInfo.current.containerSize.width
    return WidthClass.of(with(LocalDensity.current) { pixels.toDp() }.toTokenDp())
}
