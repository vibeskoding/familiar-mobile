package com.vibeskoding.familiar.app.settings

import com.vibeskoding.familiar.core.settings.Setting

/**
 * The preferences that some part of the app reads, and so the ones the settings show. A preference joins this list in
 * the change that reads it: the architecture test compares the two. The ones about updates show in a build
 * that can check for updates.
 */
internal val wiredSettings: Set<Setting<*>> = emptySet()
