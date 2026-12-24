package com.vibeskoding.familiar.app.computers

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.res.Resources
import com.vibeskoding.familiar.app.adapter.background.NoticeButton
import com.vibeskoding.familiar.host.connection.BackgroundNotice
import com.vibeskoding.familiar.ui.system.R as SystemR

private const val CHANNEL = "background_connection"
private const val SEPARATOR = " · "

/** What the person sees while [notice] holds. It never shows on the lock screen: it names computers. */
internal fun backgroundNotification(context: Context, notice: BackgroundNotice): Notification {
    createChannel(context)
    val line = lineOf(context.resources, notice)
    val open = context.packageManager.getLaunchIntentForPackage(context.packageName)
        ?.let { PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE) }
    return Notification.Builder(context, CHANNEL)
        .setSmallIcon(SystemR.drawable.ic_computer)
        .setContentText(line)
        .setStyle(Notification.BigTextStyle().bigText(line))
        .setContentIntent(open)
        .apply { NoticeButton.entries.forEach { addAction(actionOf(context, it)) } }
        .setCategory(Notification.CATEGORY_SERVICE)
        .setVisibility(Notification.VISIBILITY_SECRET)
        .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setShowWhen(false)
        .build()
}

private fun actionOf(context: Context, button: NoticeButton): Notification.Action {
    val label = when (button) {
        NoticeButton.Disconnect -> R.string.computers_disconnect
        NoticeButton.LockNow -> R.string.computers_lock_now
    }
    val press = PendingIntent.getBroadcast(context, 0, button.intent(context), PendingIntent.FLAG_IMMUTABLE)
    return Notification.Action.Builder(null, context.getString(label), press).build()
}

/** Makes the channel, or gives it its name in the current language; what the person changed in it stays. */
private fun createChannel(context: Context) {
    val name = context.getString(R.string.computers_background_channel)
    val channel = NotificationChannel(CHANNEL, name, NotificationManager.IMPORTANCE_MIN).apply {
        description = context.getString(R.string.computers_background_channel_explained)
        setShowBadge(false)
    }
    context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
}

/** "Connected to Desk · 1 working · 1 needs you" (US-057.1): only what is true now, and no zero. */
internal fun lineOf(resources: Resources, notice: BackgroundNotice): String {
    fun counted(id: Int, count: Int): String? = if (count > 0) resources.getQuantityString(id, count, count) else null

    fun computers(labels: List<String>): String? =
        labels.singleOrNull() ?: counted(R.plurals.computers_count, labels.size)

    return listOfNotNull(
        computers(notice.connected)?.let { resources.getString(R.string.computers_notice_connected, it) },
        computers(notice.connecting)?.let { resources.getString(R.string.computers_notice_connecting, it) },
        counted(R.plurals.computers_notice_working, notice.sessions.working),
        counted(R.plurals.computers_notice_waiting, notice.sessions.waiting),
    ).joinToString(SEPARATOR).ifEmpty { resources.getString(R.string.computers_background_channel) }
}
