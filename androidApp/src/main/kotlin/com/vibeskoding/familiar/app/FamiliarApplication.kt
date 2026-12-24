package com.vibeskoding.familiar.app

import android.app.Application
import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.AppServicesOwner
import kotlinx.coroutines.launch

/** Process entry point. Debug builds install the StrictMode guards first, before any other work runs. */
class FamiliarApplication :
    Application(),
    AppServicesOwner {
    private val platform by lazy { AndroidPlatform(this) }
    internal val graph: AppGraph by lazy { AppGraph(platform) }

    override val services: AppServices get() = graph

    override fun onCreate() {
        super.onCreate()
        DebugGuards.install(GuardReaction.Crash)
        graph.startQueue()
        platform.scope.launch { platform.records.purgeExpired() }
    }
}
