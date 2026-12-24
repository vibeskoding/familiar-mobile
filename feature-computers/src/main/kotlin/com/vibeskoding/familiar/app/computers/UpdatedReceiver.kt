package com.vibeskoding.familiar.app.computers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.vibeskoding.familiar.app.adapter.background.KeepAliveForegroundService
import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.AppServicesOwner
import com.vibeskoding.familiar.core.result.getOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/** Android lets a receiver start the service for about 10 s; after this time the receiver gives up its hold. */
private val LONGEST_HOLD = 8.seconds

/**
 * Android ends the app to install an update. This brings the connections back at once, with their notification, so
 * that a waiting session is not missed (TE-78). Only the system sends the event it listens for.
 */
class UpdatedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val services = (context.applicationContext as AppServicesOwner).services
        val hold = goAsync()
        services.platform.scope.launch {
            try {
                resume(services)
            } finally {
                hold.finish()
            }
        }
    }

    /** Waits until the service is up: without it Android may end the process as soon as the receiver returns. */
    private suspend fun resume(services: AppServices) {
        if (services.platform.computers.computers().first().getOrNull().isNullOrEmpty()) return
        asked.value = true
        // Starts the connection manager, which follows what was asked.
        services.connections
        withTimeoutOrNull(LONGEST_HOLD) { KeepAliveForegroundService.running.first { it } }
    }

    internal companion object {
        /** Belongs to the process: the connection manager that follows it is one per process. */
        private val asked = MutableStateFlow(false)

        val resumeAsked: StateFlow<Boolean> = asked
    }
}
