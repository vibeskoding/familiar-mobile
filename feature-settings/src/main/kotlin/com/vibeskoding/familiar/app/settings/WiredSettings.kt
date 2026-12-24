package com.vibeskoding.familiar.app.settings

import com.vibeskoding.familiar.core.settings.Setting
import com.vibeskoding.familiar.core.settings.Settings
import com.vibeskoding.familiar.core.update.UpdateSettings

/**
 * The preferences that some part of the app reads, and so the ones the settings show. A preference joins this list in
 * the change that reads it: the architecture test compares the two.
 */
internal val wiredSettings: Set<Setting<*>> =
    setOf(
        Settings.appLock,
        Settings.autoCompact,
        Settings.chatLineHeight,
        Settings.density,
        Settings.enterSends,
        Settings.keepConnected,
        Settings.lockScreenDetails,
        Settings.problemReports,
        Settings.showLiveReply,
        Settings.theme,
    )

/** What the updater reads; shown only in a build that has one. */
internal val updateSettings: Set<Setting<*>> =
    setOf(UpdateSettings.checkForUpdates, UpdateSettings.useAnyNetwork, UpdateSettings.receivePreReleases)
