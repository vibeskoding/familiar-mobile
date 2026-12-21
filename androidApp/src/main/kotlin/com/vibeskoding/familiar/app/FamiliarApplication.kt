package com.vibeskoding.familiar.app

import android.app.Application

/** Process entry point. Debug builds install the StrictMode guards first, before any other work runs. */
class FamiliarApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        DebugGuards.install(GuardReaction.Crash)
    }
}
