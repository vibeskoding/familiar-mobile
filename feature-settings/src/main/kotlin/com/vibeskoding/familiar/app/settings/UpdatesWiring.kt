package com.vibeskoding.familiar.app.settings

import android.os.Build
import com.vibeskoding.familiar.app.adapter.update.HttpClient
import com.vibeskoding.familiar.app.adapter.update.HttpManifestSource
import com.vibeskoding.familiar.app.adapter.update.HttpReleaseFiles
import com.vibeskoding.familiar.app.adapter.update.PackageApkInspector
import com.vibeskoding.familiar.app.adapter.update.PhoneForUpdates
import com.vibeskoding.familiar.app.adapter.update.PlatformSignatures
import com.vibeskoding.familiar.app.adapter.update.ReleaseFolder
import com.vibeskoding.familiar.app.adapter.update.SessionInstaller
import com.vibeskoding.familiar.app.adapter.update.buildSource
import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.presentation.update.InstalledVersion
import com.vibeskoding.familiar.app.presentation.update.UnfinishedWork
import com.vibeskoding.familiar.app.presentation.update.UpdatesModel
import com.vibeskoding.familiar.core.update.AppVersion
import com.vibeskoding.familiar.core.update.InstalledApp
import com.vibeskoding.familiar.core.update.ManifestReader
import com.vibeskoding.familiar.core.update.ReleaseChannel
import com.vibeskoding.familiar.core.update.UpdatePolicy
import com.vibeskoding.familiar.host.update.AppUpdates
import com.vibeskoding.familiar.host.update.ManifestLookup
import com.vibeskoding.familiar.host.update.UpdateDelivery
import com.vibeskoding.familiar.host.update.UpdateEngine
import com.vibeskoding.familiar.host.update.UpdateSubject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.io.File

/** The folder of a downloaded update, inside the cache: Android may delete it, and then it is downloaded again. */
private const val FOLDER = "updates"

/** Builds the updater of this build, or none when the build has nobody to trust ([UpdateSource.isOn]). */
internal class UpdatesWiring(
    private val services: AppServices,
    private val version: AppVersion,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val context get() = services.platform.context
    private val source by lazy { buildSource(context) }
    val phone by lazy { PhoneForUpdates(context) }

    private val http by lazy { HttpClient("Familiar/${version.name}", io) }
    private val lookup by lazy {
        val reader = ManifestReader(source.trust, PlatformSignatures(), Build.SUPPORTED_ABIS.toList())
        ManifestLookup(source.manifests, HttpManifestSource(http), reader, services.platform.phoneState)
    }

    /** The one updater of the process: the daily job and the screens share its state. */
    val updates: AppUpdates? by lazy { if (source.isOn) engine() else null }

    val model: UpdatesModel? by lazy { updates?.let(::model) }

    private fun model(updates: AppUpdates) = UpdatesModel(
        updates = updates,
        installed = InstalledVersion(version, services.platform.phoneState, lookup::kept),
        work = UnfinishedWork(services.approvals, services.platform.phoneState),
        mayInstall = phone::mayInstall,
    )

    private fun engine(): AppUpdates {
        val platform = services.platform
        val folder = File(context.cacheDir, FOLDER).let { place -> ReleaseFolder(place) { phone.freeBytes(place) } }
        val files = HttpReleaseFiles(folder, http, PackageApkInspector(context.packageManager), io)
        return UpdateEngine(
            subject = UpdateSubject(InstalledApp(version.build, Build.VERSION.SDK_INT), ReleaseChannel.Stable),
            lookup = lookup,
            policy = UpdatePolicy(source.trust, ReleaseChannel.Stable),
            delivery = UpdateDelivery(files, SessionInstaller(context, folder, io), phone.network),
            settings = platform.settings,
            clock = platform.clock,
        )
    }
}
