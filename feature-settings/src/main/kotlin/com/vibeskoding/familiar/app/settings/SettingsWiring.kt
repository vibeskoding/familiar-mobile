package com.vibeskoding.familiar.app.settings

import com.vibeskoding.familiar.app.adapter.about.PhonePages
import com.vibeskoding.familiar.app.adapter.about.ShippedLicences
import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.app.presentation.about.AboutUi
import com.vibeskoding.familiar.app.presentation.settings.SettingsModel

/**
 * Settings, diagnostics, reports and updates.
 *
 * Package P9 of docs/build/parallel-plan.md. It must not read a port of [services] while it is built.
 */
class SettingsWiring(val services: AppServices) {
    /** The screens of this feature. */
    val feature: Feature = SettingsFeature(::ports)

    private fun ports(): SettingsPorts {
        val platform = services.platform
        val pages = PhonePages(platform.context)
        val licences = ShippedLicences(platform.context.assets)
        return SettingsPorts(
            settings = SettingsModel(
                store = platform.settings,
                computers = platform.computers,
                clearCache = { platform.records.clearCache(it) },
                wired = wiredSettings,
            ),
            about = { AboutUi(pages.version(), looksForUpdates = false, licences.read()) },
            pages = pages,
            scope = platform.scope,
        )
    }
}
