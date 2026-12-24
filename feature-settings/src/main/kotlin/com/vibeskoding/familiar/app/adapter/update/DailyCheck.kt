package com.vibeskoding.familiar.app.adapter.update

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import java.time.Duration

private val everyDay = Duration.ofDays(1)

/** Android starts the job somewhere in the last 4 hours of the day: 2 hours around a fixed time (US-073.1). */
private val window = Duration.ofHours(4)

/** Plans [worker], the check that runs once a day while the app is closed (TE-76). */
internal class DailyCheck(private val context: Context, private val worker: Class<out ListenableWorker>) {
    /** A job that is planned already keeps its time, so opening the app often never puts the check off. */
    fun plan() {
        val request = PeriodicWorkRequest.Builder(worker, everyDay, window)
            .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    companion object {
        const val NAME = "settings.updates"
    }
}
