package com.vibeskoding.familiar.ui.system.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import com.vibeskoding.familiar.core.design.MotionTokens

private const val FULL_TURN = 360f

/**
 * An angle that turns without end. Read it only in a layer or draw block, so that a turn costs no recomposition.
 * Compose stops it when the user turned animations off in the system settings.
 */
@Composable
fun rememberTurn(): State<Float> = rememberInfiniteTransition(label = "turn").animateFloat(
    initialValue = 0f,
    targetValue = FULL_TURN,
    animationSpec = infiniteRepeatable(tween(MotionTokens.turn.value.toInt(), easing = LinearEasing)),
    label = "angle",
)
