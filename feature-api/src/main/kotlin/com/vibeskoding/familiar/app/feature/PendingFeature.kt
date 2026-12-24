package com.vibeskoding.familiar.app.feature

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import kotlin.reflect.KClass

/** Stand-in for a feature that is not built yet: it owns its [destinations] and says so on the screen. */
class PendingFeature(private val destinations: Set<KClass<out Destination>>) : Feature {
    override fun owns(destination: Destination): Boolean = destination::class in destinations

    @Composable
    override fun Content(destination: Destination, navigator: Navigator, modifier: Modifier) {
        BasicText(stringResource(R.string.api_not_built_yet), modifier.fillMaxSize())
    }
}

/** Stand-in for a slot that is not built yet: it draws nothing. */
val pendingSlot: SessionSlot = SessionSlot { _, _, _ -> }
