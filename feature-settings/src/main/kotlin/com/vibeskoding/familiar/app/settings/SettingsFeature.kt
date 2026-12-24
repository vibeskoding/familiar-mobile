package com.vibeskoding.familiar.app.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vibeskoding.familiar.app.adapter.about.PhonePages
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.app.feature.Navigator
import com.vibeskoding.familiar.app.presentation.about.AboutUi
import com.vibeskoding.familiar.app.presentation.settings.PlaceItem
import com.vibeskoding.familiar.app.presentation.settings.SettingsModel
import com.vibeskoding.familiar.app.ui.about.AboutScreen
import com.vibeskoding.familiar.app.ui.settings.SettingsActions
import com.vibeskoding.familiar.app.ui.settings.SettingsScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** What the screens of the feature work with. [scope] lives as long as the process: leaving a screen loses no tap. */
internal class SettingsPorts(
    val settings: SettingsModel,
    val about: suspend () -> AboutUi,
    val pages: PhonePages,
    val scope: CoroutineScope,
)

/** Settings and About; [ports] are asked for only when the first one is drawn. */
internal class SettingsFeature(ports: () -> SettingsPorts) : Feature {
    private val ports by lazy(ports)

    override fun owns(destination: Destination): Boolean =
        destination == Destination.Settings || destination == Destination.About

    @Composable
    override fun Content(destination: Destination, navigator: Navigator, modifier: Modifier) {
        if (destination == Destination.About) {
            About(ports, navigator, modifier)
        } else {
            Settings(ports, navigator, modifier)
        }
    }
}

@Composable
private fun Settings(ports: SettingsPorts, navigator: Navigator, modifier: Modifier) {
    val model = ports.settings
    val ui by model.ui.collectAsStateWithLifecycle(initialValue = null)
    ui?.let { shown ->
        SettingsScreen(
            ui = shown,
            actions = SettingsActions(
                back = navigator::back,
                switch = { item, on -> ports.scope.launch { model.switch(item, on) } },
                choose = { item, choice -> ports.scope.launch { model.choose(item, choice) } },
                open = { place ->
                    when (place) {
                        PlaceItem.ConnectionHealth -> navigator.open(Destination.Computers)
                        PlaceItem.AlertTypes -> ports.pages.alertTypes()
                        PlaceItem.ApprovalHistory -> navigator.open(Destination.ApprovalHistory)
                    }
                },
                about = { navigator.open(Destination.About) },
                clear = { computer -> ports.scope.launch { model.clear(computer) } },
            ),
            modifier = modifier,
        )
    }
}

@Composable
private fun About(ports: SettingsPorts, navigator: Navigator, modifier: Modifier) {
    val ui by produceState<AboutUi?>(initialValue = null) { value = ports.about() }
    ui?.let { AboutScreen(it, navigator::back, { link -> ports.pages.browse(link.address) }, modifier) }
}
