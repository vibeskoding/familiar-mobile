package com.vibeskoding.familiar.app.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vibeskoding.familiar.app.feature.AppSlot
import com.vibeskoding.familiar.app.feature.Navigator
import com.vibeskoding.familiar.app.presentation.update.UpdatesModel
import com.vibeskoding.familiar.app.ui.update.UpdateNoticeBar
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The line about updates over the app (US-073.2, US-075.1, US-075.3, US-077.1). [ports] are built off the main thread,
 * so the updater costs the start of the app nothing; the first drawing also starts the check of this launch.
 */
internal class UpdateNotices(
    private val build: CoroutineDispatcher = Dispatchers.Default,
    private val ports: () -> SettingsPorts,
) : AppSlot {
    @Composable
    override fun Content(navigator: Navigator, modifier: Modifier) {
        val built by produceState<SettingsPorts?>(initialValue = null) { value = withContext(build) { ports() } }
        built?.let { ready ->
            LaunchedEffect(ready) { ready.about.tools.opened() }
            ready.updates.model?.let { Notice(ready, it, modifier) }
        }
    }
}

@Composable
private fun Notice(ports: SettingsPorts, model: UpdatesModel, modifier: Modifier) {
    val actions = remember(ports) { ports.updateActions() }
    val notice by model.notice.collectAsStateWithLifecycle(initialValue = null)
    LaunchedEffect(ports) { ports.scope.launch { ports.updates.onLaunch() } }
    notice?.let { UpdateNoticeBar(it, actions, { shown -> ports.scope.launch { model.dismiss(shown) } }, modifier) }
}
