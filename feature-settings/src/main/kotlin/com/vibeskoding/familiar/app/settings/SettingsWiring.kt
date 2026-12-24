package com.vibeskoding.familiar.app.settings

import com.vibeskoding.familiar.app.adapter.about.PhonePages
import com.vibeskoding.familiar.app.adapter.about.ShippedLicences
import com.vibeskoding.familiar.app.adapter.report.PastExits
import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.AppSlot
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.app.presentation.about.AboutUi
import com.vibeskoding.familiar.app.presentation.settings.SettingsModel
import com.vibeskoding.familiar.app.presentation.update.UpdatesUi
import com.vibeskoding.familiar.core.report.ProblemRecorder
import com.vibeskoding.familiar.core.update.AppVersion
import com.vibeskoding.familiar.core.update.UpdateSettings
import com.vibeskoding.familiar.host.data.StoredProblems
import com.vibeskoding.familiar.host.update.AppUpdates
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Settings, diagnostics, reports and updates.
 *
 * Package P9 of docs/build/parallel-plan.md. It must not read a port of [services] while it is built.
 */
class SettingsWiring(val services: AppServices) {
    /** The screens of this feature. */
    val feature: Feature = SettingsFeature(::ports)

    /** Where every feature says that something went wrong (US-210); the first use also looks how the app last ended. */
    val problems: ProblemRecorder by lazy {
        val platform = services.platform
        StoredProblems(platform.phoneState, platform.settings, platform.clock, platform.scope).also { record ->
            platform.scope.launch { PastExits(platform.context, platform.phoneState).recordNew(record) }
        }
    }

    /** The update engine that the daily job shares with the screens; none until the updater is one per process. */
    val updates: AppUpdates? = null

    private fun ports(): SettingsPorts {
        val platform = services.platform
        val pages = PhonePages(platform.context)
        val licences = ShippedLicences(platform.context.assets)
        val version = pages.version()
        val updates = UpdatesWiring(services, version)
        val model = updates.model
        return SettingsPorts(
            settings = SettingsModel(
                store = platform.settings,
                computers = platform.computers,
                updates = model?.live?.map { UpdatesUi(version, it) } ?: flowOf(UpdatesUi(version, live = null)),
                clearCache = { platform.records.clearCache(it) },
                wired = if (model == null) wiredSettings else wiredSettings + updateSettings,
            ),
            about = { aboutUi(version, licences, isUpdaterOn = model != null) },
            pages = pages,
            updates = UpdatesPorts(model, updates.phone),
            scope = platform.scope,
        )
    }

    private suspend fun aboutUi(version: AppVersion, licences: ShippedLicences, isUpdaterOn: Boolean): AboutUi {
        val isCheckOn = services.platform.settings.observe(UpdateSettings.checkForUpdates).first()
        return AboutUi(version, looksForUpdates = isUpdaterOn && isCheckOn, licences.read())
    }

    /** News about the app itself, such as an update; it draws nothing while there is none. */
    val notices: AppSlot = AppSlot { _, _ -> }
}
