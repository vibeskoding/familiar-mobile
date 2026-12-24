package com.vibeskoding.familiar.app.settings

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.vibeskoding.familiar.app.adapter.update.UpdateNotification
import com.vibeskoding.familiar.app.adapter.update.UpdateNotificationLook
import com.vibeskoding.familiar.app.feature.AppServicesOwner
import com.vibeskoding.familiar.ui.system.R as SystemR

/**
 * One check of the updater that the screens use too, and a notification when a verified update waits. Android starts
 * it without a screen, so it finds the services at the application object. A failed check is tried again on the next
 * day (US-073.6), so the job itself always succeeds.
 */
class UpdateCheckWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val updates = (applicationContext as? AppServicesOwner)?.services?.updates
        if (updates != null) {
            updates.check()
            updateNotification(applicationContext).tellAbout(updates.state.value)
        }
        return Result.success()
    }
}

/** The notification with the words of this feature in the language of the app. */
internal fun updateNotification(context: Context) = UpdateNotification(
    context,
    UpdateNotificationLook(
        icon = SystemR.drawable.ic_cloud_download,
        channelName = context.getString(R.string.settings_update_channel),
        title = context.getString(R.string.settings_update_notify_title),
        textFor = { versionName -> context.getString(R.string.settings_update_notify_text, versionName) },
    ),
)
