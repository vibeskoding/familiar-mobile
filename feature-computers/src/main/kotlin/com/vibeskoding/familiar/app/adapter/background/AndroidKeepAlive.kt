package com.vibeskoding.familiar.app.adapter.background

import android.app.ForegroundServiceStartNotAllowedException
import android.app.Notification
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import com.vibeskoding.familiar.host.connection.BackgroundNotice
import com.vibeskoding.familiar.host.connection.KeepAliveService
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest

/** The one notification of the background connection. */
internal const val BACKGROUND_NOTICE_ID = 1

/** Sent by the Disconnect button; only this app may send and receive it. */
internal fun disconnectIntent(context: Context): Intent =
    Intent("${context.packageName}.DISCONNECT").setPackage(context.packageName)

/**
 * Keeps the process alive with a foreground service, whose notification [draw] makes. [context] is asked for only when
 * something is done.
 */
internal class AndroidKeepAlive(
    private val draw: (Context, BackgroundNotice) -> Notification,
    private val context: () -> Context,
) : KeepAliveService {
    override val running: Flow<Boolean> = KeepAliveForegroundService.running

    @Suppress("SwallowedException") // reason: the refusal is the answer; the exception says nothing more
    override fun start(notice: BackgroundNotice): Boolean {
        val context = context()
        return try {
            context.startForegroundService(KeepAliveForegroundService.intent(context, draw(context, notice)))
            true
        } catch (refused: ForegroundServiceStartNotAllowedException) {
            false
        }
    }

    /** Through the notification and not through the service: another start from the background can be refused. */
    override fun update(notice: BackgroundNotice) {
        val context = context()
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.notify(BACKGROUND_NOTICE_ID, draw(context, notice))
    }

    override fun stop() {
        val context = context()
        context.stopService(KeepAliveForegroundService.intent(context))
    }

    /** Every press on Disconnect. It listens only while there is such a button. */
    @OptIn(ExperimentalCoroutinesApi::class) // reason: flatMapLatest is the operator for a source that comes and goes
    fun disconnects(): Flow<Unit> = running.flatMapLatest { if (it) presses() else emptyFlow() }

    private fun presses(): Flow<Unit> = callbackFlow {
        val context = context()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(Unit)
            }
        }
        val filter = IntentFilter(disconnectIntent(context).action)
        context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        awaitClose { context.unregisterReceiver(receiver) }
    }
}
