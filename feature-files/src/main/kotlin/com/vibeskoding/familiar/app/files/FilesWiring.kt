package com.vibeskoding.familiar.app.files

import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.app.feature.PendingFeature

/**
 * Files, viewers, editors and changes.
 *
 * Package P8 of docs/build/parallel-plan.md. It must not read a port of [services] while it is built.
 */
class FilesWiring(val services: AppServices) {
    /** The screens of this feature. */
    val feature: Feature = PendingFeature(
        setOf(
            Destination.Files::class,
            Destination.FileView::class,
            Destination.Changes::class,
        ),
    )
}
