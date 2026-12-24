package com.vibeskoding.familiar.app.adapter.background

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import com.vibeskoding.familiar.app.computers.R
import com.vibeskoding.familiar.host.connection.BackgroundNotice
import com.vibeskoding.familiar.ui.system.R as SystemR

/** The one notification of the background connection. */
internal const val BACKGROUND_NOTICE_ID = 1

private const val CHANNEL = "background_connection"
private const val SEPARATOR = " · "

/** Sent by the Disconnect button; only this app may send and receive it. */
internal fun disconnectIntent(context: Context): Intent =
    Intent("${context.packageName}.DISCONNECT").setPackage(context.packageName)

/** What the person sees while [notice] holds. It never shows on the lock screen: it names computers. */
internal fun notificationOf(context: Context, notice: BackgroundNotice): Notification {
    val line = lineOf(context.resources, notice)
    val open = context.packageManager.getLaunchIntentForPackage(context.packageName)
        ?.let { PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE) }
    val disconnect = PendingIntent.getBroadcast(context, 0, disconnectIntent(context), PendingIntent.FLAG_IMMUTABLE)
    val button = Notification.Action.Builder(null, context.getString(R.string.computers_disconnect), disconnect)
    return Notification.Builder(context, CHANNEL)
        .setSmallIcon(SystemR.drawable.ic_computer)
        .setContentText(line)
        .setStyle(Notification.BigTextStyle().bigText(line))
        .setContentIntent(open)
        .addAction(button.build())
        .setCategory(Notification.CATEGORY_SERVICE)
        .setVisibility(Notification.VISIBILITY_SECRET)
        .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setShowWhen(false)
        .build()
}

/** Makes the channel, or gives it its name in the current language; what the person changed in it stays. */
internal fun createBackgroundChannel(context: Context) {
    val name = context.getString(R.string.computers_background_channel)
    val channel = NotificationChannel(CHANNEL, name, NotificationManager.IMPORTANCE_MIN).apply {
        description = context.getString(R.string.computers_background_channel_explained)
        setShowBadge(false)
    }
    context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
}

/** "Connected to Desk · 1 working · 1 needs you" (US-057.1): only what is true now, and no zero. */
internal fun lineOf(resources: Resources, notice: BackgroundNotice): String {
    fun counted(id: Int, count: Int): String? =
        if (count > 0) resources.getQuantityString(id, count, count) else null

    fun computers(labels: List<String>): String? =
        labels.singleOrNull() ?: counted(R.plurals.computers_count, labels.size)

    return listOfNotNull(
        computers(notice.connected)?.let { resources.getString(R.string.computers_notice_connected, it) },
        computers(notice.connecting)?.let { resources.getString(R.string.computers_notice_connecting, it) },
        counted(R.plurals.computers_notice_working, notice.sessions.working),
        counted(R.plurals.computers_notice_waiting, notice.sessions.waiting),
    ).joinToString(SEPARATOR).ifEmpty { resources.getString(R.string.computers_background_channel) }
}
