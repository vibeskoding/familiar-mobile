package com.vibeskoding.familiar.app.settings

import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.AppSlot
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.app.feature.PendingFeature

/**
 * Settings, diagnostics, reports and updates.
 *
 * Package P9 of docs/build/parallel-plan.md. It must not read a port of [services] while it is built.
 */
class SettingsWiring(val services: AppServices) {
    /** The screens of this feature. */
    val feature: Feature = PendingFeature(
        setOf(
            Destination.Settings::class,
            Destination.About::class,
        ),
    )

    /** News about the app itself, such as an update; it draws nothing while there is none. */
    val notices: AppSlot = AppSlot { _, _ -> }
}
