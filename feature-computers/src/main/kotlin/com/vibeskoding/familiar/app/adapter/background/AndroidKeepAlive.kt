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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** The one notification of the background connection. */
internal const val BACKGROUND_NOTICE_ID = 1

/** What the notification offers. */
internal enum class NoticeButton(private val action: String) {
    /** Lets every background connection go. */
    Disconnect("DISCONNECT"),

    /** The next open asks for the app lock at once. */
    LockNow("LOCK_NOW"),
    ;

    /** Sent by the button; only this app may send and receive it. */
    fun intent(context: Context): Intent = Intent("${context.packageName}.$action").setPackage(context.packageName)
}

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

    /**
     * Gives every pressed button to [answer] until it is cancelled. It listens only while there are buttons. Android
     * keeps the process alive until an answer is done, also when the service ends meanwhile.
     */
    suspend fun answerButtons(answer: suspend (NoticeButton) -> Unit): Unit = coroutineScope {
        val answers = this
        running.collectLatest { up -> if (up) listen(answers, answer) }
    }

    private suspend fun listen(answers: CoroutineScope, answer: suspend (NoticeButton) -> Unit) {
        val context = context()
        val buttons = NoticeButton.entries.associateBy { it.intent(context).action }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val button = buttons[intent.action] ?: return
                val hold = goAsync()
                answers.launch {
                    try {
                        answer(button)
                    } finally {
                        hold.finish()
                    }
                }
            }
        }
        val filter = IntentFilter().apply { buttons.keys.forEach(::addAction) }
        context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        try {
            awaitCancellation()
        } finally {
            context.unregisterReceiver(receiver)
        }
    }
}
