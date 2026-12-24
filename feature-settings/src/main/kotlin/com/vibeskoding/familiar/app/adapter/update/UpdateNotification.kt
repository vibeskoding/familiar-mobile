package com.vibeskoding.familiar.app.adapter.update

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import com.vibeskoding.familiar.core.update.UpdateState

/** The words and the icon of the notification; [textFor] takes the name of the version. */
internal class UpdateNotificationLook(
    val icon: Int,
    val channelName: String,
    val title: String,
    val textFor: (versionName: String) -> String,
)

/**
 * "Update ready" while the app is closed (US-075.1). It only opens the app, where the install starts with a tap: an
 * install from here could not see an open card or an unsent message.
 */
internal class UpdateNotification(private val context: Context, private val look: UpdateNotificationLook) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun tellAbout(state: UpdateState) {
        if (state !is UpdateState.Ready || !manager.areNotificationsEnabled()) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, look.channelName, NotificationManager.IMPORTANCE_LOW),
        )
        manager.notify(ID, notification(state.offer.manifest.versionName))
    }

    /** The app is open and shows its own line. */
    fun putAway() = manager.cancel(ID)

    private fun notification(versionName: String): Notification = Notification.Builder(context, CHANNEL)
        .setSmallIcon(look.icon)
        .setContentTitle(look.title)
        .setContentText(look.textFor(versionName))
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
