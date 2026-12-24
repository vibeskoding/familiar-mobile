package com.vibeskoding.familiar.app.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.vibeskoding.familiar.app.feature.Destination

/**
 * Tells [report] which [places] the person can see, each time they change. It gets an empty list as soon as nothing is
 * drawn: the app is not on the screen, or this left the composition, as it does behind the app lock.
 */
@Composable
internal fun ReportPlaces(places: List<Destination>, report: (List<Destination>) -> Unit) {
    val current by rememberUpdatedState(places)
    val tell by rememberUpdatedState(report)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            try {
                snapshotFlow { current }.collect { tell(it) }
            } finally {
                tell(emptyList())
            }
        }
    }
}
