package com.vibeskoding.familiar.ui.system.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vibeskoding.familiar.core.design.Argb
import com.vibeskoding.familiar.core.design.Dp
import com.vibeskoding.familiar.core.design.Sp
import androidx.compose.ui.unit.Dp as ComposeDp

/** The Compose colour for a token colour; the alpha channel is kept. */
fun Argb.toColor(): Color = Color(value.toInt())

/** The Compose length for a token length. */
fun Dp.toComposeDp(): ComposeDp = value.dp

/** The Compose text size for a token text size. */
fun Sp.toTextUnit(): TextUnit = value.sp

/** The token length for a Compose length, to ask a layout rule of `shared-core`. */
fun ComposeDp.toTokenDp(): Dp = Dp(value)
