package com.vibeskoding.familiar.app.files

import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.host.files.DraftStore

/**
 * Files, viewers, editors and changes.
 *
 * Package P8 of docs/build/parallel-plan.md. It must not read a port of [services] while it is built.
 */
class FilesWiring(val services: AppServices) {
    private val screens = FilesFeature(services)

    /** The screens of this feature. */
    val feature: Feature = screens

    /**
     * The unsaved edits. From the first call on, those of a removed computer are deleted; the process calls it when it
     * starts, so that nothing stays behind when no file is opened.
     */
    fun startDrafts(): DraftStore = screens.drafts
}
