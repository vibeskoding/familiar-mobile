package com.vibeskoding.familiar.app.settings

import com.vibeskoding.familiar.app.adapter.about.PhonePages
import com.vibeskoding.familiar.app.adapter.about.ShippedLicences
import com.vibeskoding.familiar.app.adapter.report.PastExits
import com.vibeskoding.familiar.app.adapter.update.DailyCheck
import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.AppSlot
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.app.presentation.about.AboutUi
import com.vibeskoding.familiar.app.presentation.settings.RecordedCache
import com.vibeskoding.familiar.app.presentation.settings.SettingsModel
import com.vibeskoding.familiar.app.presentation.update.LaunchCheck
import com.vibeskoding.familiar.app.presentation.update.UpdatesUi
import com.vibeskoding.familiar.core.report.ProblemRecorder
import com.vibeskoding.familiar.core.update.AppVersion
import com.vibeskoding.familiar.core.update.UpdateSettings
import com.vibeskoding.familiar.host.computer.SetupProgress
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
class SettingsWiring(
    val services: AppServices,
    /**
     * The texts of the chats the phone holds, so a report can hide what was pasted from them (US-212.2); null while
     * nothing provides them, and the report sheet says so.
     */
    private val chatTexts: (() -> Sequence<String>)?,
) {
    private val pages by lazy { PhonePages(services.platform.context) }
    private val updating by lazy { UpdatesWiring(services, pages.version()) }
    private val ports by lazy(::buildPorts)

    /** The screens of this feature. */
    val feature: Feature = SettingsFeature { ports }

    /** News about the app itself, such as an update; it draws nothing while there is none. */
    val notices: AppSlot = UpdateNotices { ports }

    /** The updater of this process, or null in a build that has nobody to trust; the daily job asks it (TE-76). */
    val updates: AppUpdates? get() = updating.updates

    /** Where every feature says that something went wrong (US-210); the first use also looks how the app last ended. */
    val problems: ProblemRecorder get() = record

    private val record: StoredProblems by lazy {
        val platform = services.platform
        StoredProblems(platform.phoneState, platform.settings, platform.clock, platform.scope).also { record ->
            platform.scope.launch { PastExits(platform.context, platform.phoneState).recordNew(record) }
        }
    }

    private fun buildPorts(): SettingsPorts {
        val platform = services.platform
        val licences = ShippedLicences(platform.context.assets)
        val version = pages.version()
        val model = updating.model
        return SettingsPorts(
            settings = SettingsModel(
                store = platform.settings,
                computers = platform.computers,
                updates = model?.live?.map { UpdatesUi(version, it) } ?: flowOf(UpdatesUi(version, live = null)),
                cache = RecordedCache(platform.records),
                wired = if (model == null) wiredSettings else wiredSettings + updateSettings,
            ),
            about = { aboutUi(version, licences, isUpdaterOn = model != null) },
            pages = pages,
            report = { reportPorts(services, record.problems, pages, version, chatTexts) },
            updates = UpdatesPorts(model, updating.phone) {
                val updates = updates ?: return@UpdatesPorts
                updateNotification(platform.context).putAway()
                val daily = DailyCheck(platform.context, UpdateCheckWorker::class.java)
                LaunchCheck(SetupProgress(platform.phoneState).isDone, updates, daily::plan).start()
            },
            scope = platform.scope,
        )
    }

    private suspend fun aboutUi(version: AppVersion, licences: ShippedLicences, isUpdaterOn: Boolean): AboutUi {
        val isCheckOn = services.platform.settings.observe(UpdateSettings.checkForUpdates).first()
        return AboutUi(version, looksForUpdates = isUpdaterOn && isCheckOn, licences.read())
    }
}
