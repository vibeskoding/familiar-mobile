package com.vibeskoding.familiar.app

import android.app.Application
import android.os.Process
import com.vibeskoding.familiar.app.computers.ComputersWiring
import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.AppServicesOwner
import kotlinx.coroutines.launch

/** Process entry point. Debug builds install the StrictMode guards first, before any other work runs. */
class FamiliarApplication :
    Application(),
    AppServicesOwner {
    internal val platform by lazy { AndroidPlatform(this) }
    internal val graph: AppGraph by lazy { AppGraph(platform) }

    override val services: AppServices get() = graph

    override fun onCreate() {
        super.onCreate()
        // The picture service draws in an isolated process, which may not open the store or any other file.
        if (Process.isIsolated()) return
        installGuards()
        ComputersWiring.prepareProcess()
        graph.startQueue()
        platform.scope.launch { followThemeChoice(this@FamiliarApplication, platform.settings) }
        platform.scope.launch { graph.startDrafts() }
        platform.scope.launch { platform.records.purgeExpired() }
    }

    /**
     * The app only logs a violation: a phone's own framework raises some while it draws a window, and ending the
     * process for those closed the app on the owner's phone (2026-12-24). A test that wants more installs it itself.
     */
    internal fun installGuards() = DebugGuards.install(GuardReaction.Log)
}
