package com.vibeskoding.familiar.app.computers

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.vibeskoding.familiar.core.notify.AlertKind

/** Every kind of notification of this feature, each to be silenced alone in the settings of Android (US-055.1). */
internal enum class AlertChannel(val id: String, val label: Int, val explained: Int, val importance: Int) {
    NeedsYou(
        "needs_you",
        R.string.computers_channel_needs_you,
        R.string.computers_channel_needs_you_explained,
        NotificationManager.IMPORTANCE_HIGH,
    ),
    Finished(
        "finished",
        R.string.computers_channel_finished,
        R.string.computers_channel_finished_explained,
        NotificationManager.IMPORTANCE_DEFAULT,
    ),
    Stopped(
        "stopped",
        R.string.computers_channel_stopped,
        R.string.computers_channel_stopped_explained,
        NotificationManager.IMPORTANCE_DEFAULT,
    ),
    Connection(
        "connection",
        R.string.computers_channel_connection,
        R.string.computers_channel_connection_explained,
        NotificationManager.IMPORTANCE_LOW,
    ),
    Background(
        "background_connection",
        R.string.computers_background_channel,
        R.string.computers_background_channel_explained,
        NotificationManager.IMPORTANCE_MIN,
    ),
    ;

    companion object {
        /** The channel table of US-017.2. */
        fun of(kind: AlertKind): AlertChannel = when (kind) {
            AlertKind.Approval, AlertKind.Question, AlertKind.PlanReview, AlertKind.Waiting -> NeedsYou
            AlertKind.Finished -> Finished
            AlertKind.Stopped -> Stopped
        }

        /** Makes the channels, or names them in the current language; what the person changed in them stays. */
        fun createAll(context: Context) {
            val channels = entries.map { channel ->
                NotificationChannel(channel.id, context.getString(channel.label), channel.importance).apply {
                    description = context.getString(channel.explained)
                    setShowBadge(channel == NeedsYou)
                }
            }
            context.getSystemService(NotificationManager::class.java).createNotificationChannels(channels)
        }
    }
}
