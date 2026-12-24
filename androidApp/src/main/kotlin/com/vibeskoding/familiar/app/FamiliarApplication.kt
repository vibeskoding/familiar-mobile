package com.vibeskoding.familiar.app

import android.app.Application

/** Process entry point. Debug builds install the StrictMode guards first, before any other work runs. */
class FamiliarApplication : Application() {
    /** The object graph of the process. */
    internal val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        DebugGuards.install(GuardReaction.Crash)
    }
}
