package com.vibeskoding.familiar.app

import android.app.Application

/** Process entry point. Debug builds install the StrictMode guards first, before any other work runs. */
class FamiliarApplication : Application() {
    internal val graph: AppGraph by lazy { AppGraph(AndroidPlatform(this)) }

    override fun onCreate() {
        super.onCreate()
        DebugGuards.install(GuardReaction.Crash)
    }
}
