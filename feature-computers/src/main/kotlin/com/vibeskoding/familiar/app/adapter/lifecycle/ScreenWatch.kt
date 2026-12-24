package com.vibeskoding.familiar.app.adapter.lifecycle

import android.app.Activity
import android.app.ActivityManager
import android.app.ActivityManager.RunningAppProcessInfo
import android.app.Application
import android.content.Context
import android.os.Bundle
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow

/** Whether a screen of the app is visible. [context] is asked for only when the watch starts. */
internal class ScreenWatch(private val context: () -> Context) {
    fun onScreen(): Flow<Boolean> = callbackFlow {
        val application = context().applicationContext as Application
        val callbacks = StartedActivities { trySend(it) }
        // The first activity may have started before the watch did, and then nothing calls back for it.
        trySend(isVisibleNow())
        application.registerActivityLifecycleCallbacks(callbacks)
        awaitClose { application.unregisterActivityLifecycleCallbacks(callbacks) }
    }.buffer(Channel.CONFLATED)

    private fun isVisibleNow(): Boolean {
        val importance = RunningAppProcessInfo().also(ActivityManager::getMyMemoryState).importance
        return importance == RunningAppProcessInfo.IMPORTANCE_FOREGROUND ||
            importance == RunningAppProcessInfo.IMPORTANCE_VISIBLE
    }
}

/** Reports whether any activity is started; one that Android builds again at once counts as staying. */
private class StartedActivities(private val report: (Boolean) -> Unit) : Application.ActivityLifecycleCallbacks {
    private val started = mutableSetOf<Activity>()

    override fun onActivityStarted(activity: Activity) {
        started += activity
        report(true)
    }

    override fun onActivityStopped(activity: Activity) {
        started -= activity
        if (!activity.isChangingConfigurations) report(started.isNotEmpty())
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit

    override fun onActivityResumed(activity: Activity) = Unit

    override fun onActivityPaused(activity: Activity) = Unit

    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

    override fun onActivityDestroyed(activity: Activity) = Unit
}
