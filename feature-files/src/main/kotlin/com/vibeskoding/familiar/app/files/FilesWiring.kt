package com.vibeskoding.familiar.app.files

import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.Feature

/**
 * Files, viewers, editors and changes.
 *
 * Package P8 of docs/build/parallel-plan.md. It must not read a port of [services] while it is built.
 */
class FilesWiring(val services: AppServices) {
    /** The screens of this feature. */
    val feature: Feature = FilesFeature(services)
}
