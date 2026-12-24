package com.vibeskoding.familiar.app.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vibeskoding.familiar.app.adapter.about.PhonePages
import com.vibeskoding.familiar.app.adapter.update.PhoneForUpdates
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.app.feature.Navigator
import com.vibeskoding.familiar.app.presentation.about.AboutLink
import com.vibeskoding.familiar.app.presentation.about.AboutUi
import com.vibeskoding.familiar.app.presentation.settings.PlaceItem
import com.vibeskoding.familiar.app.presentation.settings.SettingsModel
import com.vibeskoding.familiar.app.presentation.update.UpdatesModel
import com.vibeskoding.familiar.app.ui.about.AboutScreen
import com.vibeskoding.familiar.app.ui.about.AboutTools
import com.vibeskoding.familiar.app.ui.about.rememberExport
import com.vibeskoding.familiar.app.ui.settings.SettingsActions
import com.vibeskoding.familiar.app.ui.settings.SettingsMoves
import com.vibeskoding.familiar.app.ui.settings.SettingsScreen
import com.vibeskoding.familiar.app.ui.update.UpdateActions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** What the screens of the feature work with. [scope] lives as long as the process: leaving a screen loses no tap. */
internal class SettingsPorts(
    val settings: SettingsModel,
    val about: AboutSide,
    val pages: PhonePages,
    /** Built when the report sheet first opens. */
    report: () -> ReportPorts,
    val updates: UpdatesPorts,
    val scope: CoroutineScope,
) {
    val report: ReportPorts by lazy(report)
}

/** The About page: what it reads, and its Usage and Diagnostics. */
internal class AboutSide(val page: suspend () -> AboutUi, val tools: AboutPorts)

/** [model] is null in a build that never looks for updates; [onLaunch] looks for one when the app opens. */
internal class UpdatesPorts(val model: UpdatesModel?, val phone: PhoneForUpdates, val onLaunch: suspend () -> Unit)

/** What a tap does; the work goes on in the scope of the process when its screen is left. */
internal fun SettingsPorts.updateActions() = UpdateActions(
    check = { scope.launch { updates.model?.check() } },
    download = { scope.launch { updates.model?.download() } },
    install = { scope.launch { updates.model?.install() } },
    openPermissionPage = { pages.open(updates.phone.permissionPage()) },
    recheckPermission = { updates.model?.recheckPermission() },
)

/** Settings, About and the report sheet; [ports] are asked for only when the first one is drawn. */
internal class SettingsFeature(ports: () -> SettingsPorts) : Feature {
    private val ports by lazy(ports)

    override fun owns(destination: Destination): Boolean =
        destination == Destination.Settings || destination == Destination.About || destination is Destination.Report

    @Composable
    override fun Content(destination: Destination, navigator: Navigator, modifier: Modifier) {
        if (destination is Destination.Report) {
            Report(ports.report, destination.code, navigator, modifier)
        } else if (destination == Destination.About) {
            About(ports, navigator, modifier)
        } else {
            Settings(ports, navigator, modifier)
        }
    }
}

@Composable
private fun Settings(ports: SettingsPorts, navigator: Navigator, modifier: Modifier) {
    val model = ports.settings
    val updateActions = remember(ports) { ports.updateActions() }
    val ui by model.ui.collectAsStateWithLifecycle(initialValue = null)
    ui?.let { shown ->
        SettingsScreen(
            ui = shown,
            actions = SettingsActions(
                moves = movesOf(ports, navigator),
                switch = { item, on -> ports.scope.launch { model.switch(item, on) } },
                choose = { item, choice -> ports.scope.launch { model.choose(item, choice) } },
                slide = { item, value -> ports.scope.launch { model.slide(item, value) } },
                clear = { computer -> ports.scope.launch { model.clear(computer) } },
                updates = updateActions,
            ),
            modifier = modifier,
        )
    }
}

private fun movesOf(ports: SettingsPorts, navigator: Navigator) = SettingsMoves(
    back = navigator::back,
    open = { place ->
        when (place) {
            PlaceItem.ConnectionHealth -> navigator.open(Destination.Computers)
            PlaceItem.AlertTypes -> ports.pages.alertTypes()
            PlaceItem.ApprovalHistory -> navigator.open(Destination.ApprovalHistory)
        }
    },
    about = { navigator.open(Destination.About) },
    report = { navigator.open(Destination.Report()) },
)

@Composable
private fun About(ports: SettingsPorts, navigator: Navigator, modifier: Modifier) {
    val ui by produceState<AboutUi?>(initialValue = null) { value = ports.about.page() }
    val canReport by ports.settings.canReport.collectAsStateWithLifecycle(initialValue = false)
    val report = { navigator.open(Destination.Report()) }.takeIf { canReport }
    val usage by ports.about.tools.usage.collectAsStateWithLifecycle(initialValue = null)
    val exportFailed by ports.about.tools.exportFailed.collectAsStateWithLifecycle()
    val export = rememberExport(ports.about.tools::export)
    val tools = AboutTools(usage, exportFailed, ports.about.tools::resetUsage, export)
    ui?.let {
        val browse = { link: AboutLink -> ports.pages.browse(link.address) }
        AboutScreen(it, navigator::back, browse, modifier, report, tools)
    }
}
