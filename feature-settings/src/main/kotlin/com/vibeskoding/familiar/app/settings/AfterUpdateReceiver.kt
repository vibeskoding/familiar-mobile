package com.vibeskoding.familiar.app.settings

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.vibeskoding.familiar.app.feature.AppServicesOwner
import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.host.connection.HostConnections
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Android gives a receiver about ten seconds before it counts as stuck; this stays below that. */
private const val RECONNECT_WINDOW_MILLIS = 9_000L

/**
 * After the app replaced itself (TE-78): Android ended the process and with it the connections and the service that
 * holds them. Asking for the connections builds them again, and they start that service by their own rule. The
 * broadcast is held open until a computer is reached, or for [RECONNECT_WINDOW_MILLIS].
 */
class AfterUpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val services = (context.applicationContext as? AppServicesOwner)?.services ?: return
        updateNotification(context).putAway()
        val held = goAsync()
        services.platform.scope.launch {
            try {
                untilReached(services.connections)
            } finally {
                held.finish()
            }
        }
    }
}

/** True as soon as one computer is reached; false when the window passed without one. */
internal suspend fun untilReached(connections: HostConnections): Boolean = withTimeoutOrNull(RECONNECT_WINDOW_MILLIS) {
    connections.states().first { states -> states.values.any { it is ConnectionState.Online } }
} != null
