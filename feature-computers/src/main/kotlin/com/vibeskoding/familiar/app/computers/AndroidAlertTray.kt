package com.vibeskoding.familiar.app.computers

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.shell.PlaceLink
import com.vibeskoding.familiar.core.notify.AlertKind
import com.vibeskoding.familiar.core.notify.AwaySummary
import com.vibeskoding.familiar.core.notify.SessionAlert
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.notify.AlertTray
import com.vibeskoding.familiar.ui.system.R as SystemR

private const val ALERT_ID = 2
private const val TAG = "alert"
private const val DENY_TAG = "deny"

/** The alerts as notifications of Android. [context] is asked for only when something is done. */
internal class AndroidAlertTray(private val context: () -> Context) : AlertTray {
    private val manager get() = context().getSystemService(NotificationManager::class.java)

    override fun clear() {
        AlertChannel.createAll(context())
        val ours = manager.activeNotifications.filter { it.tag?.startsWith("$TAG.") == true }
        ours.forEach { manager.cancel(it.tag, ALERT_ID) }
    }

    override fun show(alert: SessionAlert, rings: Boolean) {
        val context = context()
        val words = textOf(context.resources, alert)
        val builder = notificationOf(context, AlertChannel.of(alert.kind), words.title, words.text)
            .setSmallIcon(iconOf(alert.kind))
            .setContentIntent(openIntent(context, alert))
            .setGroup(groupOf(alert.session.computerId))
            // Android has no "without a sound" for one notification: a member leaves the sound to its group instead.
            .setGroupAlertBehavior(if (rings) Notification.GROUP_ALERT_CHILDREN else Notification.GROUP_ALERT_SUMMARY)
            // A request stays until it is answered, also when the app lock is not opened after the tap (US-054.5).
            .setAutoCancel(!alert.kind.needsPerson)
        if (alert.showsOnLockScreen) {
            builder.setVisibility(Notification.VISIBILITY_PUBLIC)
        } else {
            builder.setPublicVersion(hidden(context, AlertChannel.of(alert.kind), words.onLockScreen))
        }
        if (alert.kind.needsPerson) builder.addActions(context, alert)
        manager.notify(tagOf(alert.session), ALERT_ID, builder.build())
    }

    override fun takeAway(session: SessionRef) = manager.cancel(tagOf(session), ALERT_ID)

    override fun group(computerId: Long, alerts: List<SessionAlert>) {
        val group = groupOf(computerId)
        if (alerts.isEmpty()) return manager.cancel(group, ALERT_ID)
        val context = context()
        val channel = AlertChannel.of(alerts.minBy { AlertChannel.of(it.kind) }.kind)
        val count = context.resources.getQuantityString(R.plurals.computers_alert_sessions, alerts.size, alerts.size)
        val notification = notificationOf(context, channel, alerts.first().computer, count)
            .setSmallIcon(SystemR.drawable.ic_notifications)
            .setContentIntent(openApp(context))
            .setGroup(group)
            .setGroupSummary(true)
            .setGroupAlertBehavior(Notification.GROUP_ALERT_CHILDREN)
            .setPublicVersion(hidden(context, channel, count))
            .setAutoCancel(true)
        manager.notify(group, ALERT_ID, notification.build())
    }

    override fun summary(computerId: Long, summary: AwaySummary?) {
        val tag = "$TAG.away.$computerId"
        if (summary == null) return manager.cancel(tag, ALERT_ID)
        val context = context()
        val text = awayText(context.resources, summary)
        val open = openApp(context)
        val notification = notificationOf(context, AlertChannel.Connection, summary.computer, text)
            .setSmallIcon(SystemR.drawable.ic_history)
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(null, context.getString(R.string.computers_away_show), open).build())
            .setPublicVersion(hidden(context, AlertChannel.Connection, text))
            .setAutoCancel(true)
        manager.notify(tag, ALERT_ID, notification.build())
    }

    /** "Deny" did not reach the computer. The person must know, because the alert it was pressed on may be gone. */
    fun notDenied() {
        val context = context()
        val title = context.getString(R.string.computers_alert_not_denied)
        val text = context.getString(R.string.computers_alert_not_denied_explained)
        val notification = notificationOf(context, AlertChannel.NeedsYou, title, text)
            .setSmallIcon(SystemR.drawable.ic_error)
            .setContentIntent(openApp(context))
            .setAutoCancel(true)
        manager.notify(DENY_TAG, ALERT_ID, notification.build())
    }

    /** Deny and Open only: a request is never allowed from a notification (DEC-23). */
    private fun Notification.Builder.addActions(context: Context, alert: SessionAlert) {
        val decision = alert.decisionId
        if (alert.kind == AlertKind.Approval && decision != null) {
            val deny = DenyReceiver.pendingIntent(context, decision)
            addAction(Notification.Action.Builder(null, context.getString(R.string.computers_alert_deny), deny).build())
        }
        val open = context.getString(R.string.computers_alert_open)
        addAction(Notification.Action.Builder(null, open, openIntent(context, alert)).build())
    }

    private fun tagOf(session: SessionRef) = "$TAG.session.${session.computerId}.${session.sessionId.value}"

    private fun groupOf(computerId: Long) = "$TAG.computer.$computerId"
}

private fun iconOf(kind: AlertKind): Int = when (kind) {
    AlertKind.Approval, AlertKind.Question, AlertKind.PlanReview, AlertKind.Waiting -> SystemR.drawable.ic_notifications
    AlertKind.Finished -> SystemR.drawable.ic_check
    AlertKind.Stopped -> SystemR.drawable.ic_error
}

private fun notificationOf(context: Context, channel: AlertChannel, title: String, text: String): Notification.Builder =
    Notification.Builder(context, channel.id)
        .setContentTitle(title)
        .setContentText(text)
        .setStyle(Notification.BigTextStyle().bigText(text))
        .setVisibility(Notification.VISIBILITY_PRIVATE)

/** What the lock screen shows instead: no name, command, path or project (US-054.2). */
private fun hidden(context: Context, channel: AlertChannel, text: String): Notification =
    Notification.Builder(context, channel.id)
        .setSmallIcon(SystemR.drawable.ic_notifications)
        .setContentTitle(text)
        .build()

/** The session, and above it the card: Back leads through them to the list (US-054.7). */
private fun openIntent(context: Context, alert: SessionAlert): PendingIntent {
    val places = listOfNotNull(Destination.Chat(alert.session), alert.decisionId?.let(Destination::Decision))
    return PendingIntent.getActivity(context, 0, PlaceLink.intent(context, places), PendingIntent.FLAG_IMMUTABLE)
}

/** Opens the app where the person left it. */
internal fun openApp(context: Context): PendingIntent? = context.packageManager
    .getLaunchIntentForPackage(context.packageName)
    ?.let { PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE) }
