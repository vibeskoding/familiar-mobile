package com.vibeskoding.familiar.app

import android.app.Application

/** Process entry point. Debug builds install the StrictMode guards first, before any other work runs. */
class FamiliarApplication : Application() {
    internal val graph: AppGraph by lazy { AppGraph(AndroidPlatform(this)) }

    override fun onCreate() {
        super.onCreate()
        installGuards()
    }

    /**
     * The app only logs a violation: a phone's own framework raises some while it draws a window, and ending the
     * process for those closed the app on the owner's phone (2026-12-24). A test that wants more installs it itself.
     */
    internal fun installGuards() = DebugGuards.install(GuardReaction.Log)
}
