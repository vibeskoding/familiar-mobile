package com.vibeskoding.familiar.app.adapter.update

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.vibeskoding.familiar.app.feature.AppServicesOwner
import java.time.Duration

private val everyDay = Duration.ofDays(1)

/** Android starts the job somewhere in the last 4 hours of the day: 2 hours around a fixed time (US-073.1). */
private val window = Duration.ofHours(4)

/** Plans the check that runs once a day while the app is closed (TE-76). */
internal class DailyCheck(private val context: Context) {
    /** A job that is planned already keeps its time, so opening the app often never puts the check off. */
    fun plan() {
        val request = PeriodicWorkRequest.Builder(UpdateCheckWorker::class.java, everyDay, window)
            .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    companion object {
        const val NAME = "settings.updates"
    }
}

/**
 * One check of the updater that the screens use too, and a notification when a verified update waits. A failed check
 * is tried again on the next day (US-073.6), so the job itself always succeeds.
 */
class UpdateCheckWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val updates = (applicationContext as? AppServicesOwner)?.services?.updates
        if (updates != null) {
            updates.check()
            UpdateNotification(applicationContext).tellAbout(updates.state.value)
        }
        return Result.success()
    }
}
