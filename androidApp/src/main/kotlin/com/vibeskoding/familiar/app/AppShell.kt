package com.vibeskoding.familiar.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.toColor

/** One pane for now; package P1 makes it the adaptive scaffold (TE-154, TE-159, TE-147). */
@Composable
internal fun AppShell(features: List<Feature>) {
    val stack = remember { BackStack(Destination.Sessions) }
    BackHandler(enabled = stack.canGoBack, onBack = stack::back)
    Box(Modifier.fillMaxSize().background(FamiliarTheme.palette.surface.background.toColor()).safeDrawingPadding()) {
        val place = stack.current
        features.first { it.owns(place) }.Content(place, stack, Modifier)
    }
}
