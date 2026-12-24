package com.vibeskoding.familiar.app.computers

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.vibeskoding.familiar.app.feature.AppServicesOwner
import com.vibeskoding.familiar.core.result.Outcome
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.seconds

private const val EXTRA_DECISION = "decision"

/** Android calls the app hung when a receiver holds it for 10 s; the answer itself goes on after this time. */
private val LONGEST_HOLD = 8.seconds

/**
 * "Deny" of a notification: a plain no without a text, which needs no unlock (US-054.4). It is declared in the
 * manifest and not made with the notification, so that the button also works, or says that it did not, after Android
 * ended the process. Only this app can reach it.
 */
class DenyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val decision = intent.getStringExtra(EXTRA_DECISION) ?: return
        val application = context.applicationContext
        val services = (application as AppServicesOwner).services
        // A second press while the first is on its way, or after it arrived, is the same "no".
        if (!pressed.add(decision)) return
        val hold = goAsync()
        services.platform.scope.launch {
            try {
                val answer = launch {
                    val result = services.approvals.deny(decision)
                    if (result is Outcome.Failure) {
                        pressed -= decision
                        AndroidAlertTray { application }.notDenied()
                    }
                }
                withTimeoutOrNull(LONGEST_HOLD) { answer.join() }
            } finally {
                hold.finish()
            }
        }
    }

    internal companion object {
        /** The requests that were denied here; a process sees few of them. */
        private val pressed: MutableSet<String> = ConcurrentHashMap.newKeySet()

        /** The identifier keeps the buttons of two requests apart. */
        fun pendingIntent(context: Context, decisionId: String): PendingIntent {
            val intent = Intent(context, DenyReceiver::class.java)
                .setIdentifier(decisionId)
                .putExtra(EXTRA_DECISION, decisionId)
            return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
        }
    }
}
