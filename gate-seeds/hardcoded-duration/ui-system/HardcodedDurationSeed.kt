package com.vibeskoding.familiar.ui.system.seed

import androidx.compose.animation.core.tween

/** Seeded violation: a literal animation duration in Compose code (TE-05). */
fun seededTween() = tween<Float>(durationMillis = 300)
