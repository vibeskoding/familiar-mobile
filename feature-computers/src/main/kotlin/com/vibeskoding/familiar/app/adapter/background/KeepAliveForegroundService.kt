package com.vibeskoding.familiar.app.adapter.background

import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

private const val EXTRA_NOTICE = "notice"

/**
 * Keeps the process alive while the connections of the app are needed in the background (US-057, TE-58). It does no
 * work itself and knows only the notification it was started with.
 */
class KeepAliveForegroundService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notice = intent?.getParcelableExtra(EXTRA_NOTICE, Notification::class.java)
        if (notice == null) {
            stopSelf(startId)
        } else {
            startForeground(BACKGROUND_NOTICE_ID, notice)
            up.value = true
        }
        // Never started again by Android: without the process there is no connection to keep.
        return START_NOT_STICKY
    }

    /** Android sets no time limit for this type today; if it ever does, ending late would be an error of the app. */
    override fun onTimeout(startId: Int, fgsType: Int) = stopSelf()

    override fun onDestroy() {
        up.value = false
        super.onDestroy()
    }

    internal companion object {
        /** Android creates the service and at most one of it, so its state belongs to the process. */
        private val up = MutableStateFlow(false)

        val running: StateFlow<Boolean> = up

        fun intent(context: Context): Intent = Intent(context, KeepAliveForegroundService::class.java)

        fun intent(context: Context, notice: Notification): Intent = intent(context).putExtra(EXTRA_NOTICE, notice)
    }
}
