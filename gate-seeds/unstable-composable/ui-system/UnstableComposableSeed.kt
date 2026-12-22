package com.vibeskoding.familiar.ui.system.seed

import androidx.compose.runtime.Composable

/** Seeded violation: a screen-level composable with an unstable parameter must fail the stability gate (TE-119). */
@Composable
fun SeededListScreen(items: MutableList<String>) {
    check(items.isNotEmpty())
}
