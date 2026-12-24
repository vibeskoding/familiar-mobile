package com.vibeskoding.familiar.app.adapter.update

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import com.vibeskoding.familiar.app.settings.R
import com.vibeskoding.familiar.core.update.UpdateState
import com.vibeskoding.familiar.ui.system.R as SystemR

/**
 * "Update ready" while the app is closed (US-075.1). It only opens the app, where the install starts with a tap: an
 * install from here could not see an open card or an unsent message.
 */
internal class UpdateNotification(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun tellAbout(state: UpdateState) {
        if (state !is UpdateState.Ready || !manager.areNotificationsEnabled()) return
        val channel = NotificationChannel(
            CHANNEL,
            context.getString(R.string.settings_update_channel),
            NotificationManager.IMPORTANCE_LOW,
        )
        manager.createNotificationChannel(channel)
        manager.notify(ID, notification(state.offer.manifest.versionName))
    }

    /** The app is open and shows its own line. */
    fun putAway() = manager.cancel(ID)

    private fun notification(versionName: String): Notification = Notification.Builder(context, CHANNEL)
        .setSmallIcon(SystemR.drawable.ic_cloud_download)
        .setContentTitle(context.getString(R.string.settings_update_notify_title))
        .setContentText(context.getString(R.string.settings_update_notify_text, versionName))
        .setContentIntent(openApp())
        .setOnlyAlertOnce(true)
        .setAutoCancel(true)
        .build()

    private fun openApp(): PendingIntent? = context.packageManager.getLaunchIntentForPackage(context.packageName)
        ?.let { PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE) }

    companion object {
        const val CHANNEL = "settings.updates"
        private const val ID = 7300
    }
}
