package com.vibeskoding.familiar.app.computers

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vibeskoding.familiar.app.adapter.lifecycle.ScreenWatch
import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.ui.computers.HideableLine
import com.vibeskoding.familiar.app.ui.computers.NotifyExplanation
import com.vibeskoding.familiar.core.approval.PendingDecision
import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.notify.ComputerReach
import com.vibeskoding.familiar.core.notify.NotifyConsent
import com.vibeskoding.familiar.core.notify.NotifyPlace
import com.vibeskoding.familiar.core.notify.NotifyPrompt
import com.vibeskoding.familiar.core.notify.promptOf
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.settings.Settings
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.notify.Notifier
import com.vibeskoding.familiar.host.notify.NotifierInputs
import com.vibeskoding.familiar.host.notify.NotifyConsents
import com.vibeskoding.familiar.host.notify.ToldWaits
import com.vibeskoding.familiar.ui.system.component.Banner
import com.vibeskoding.familiar.ui.system.component.BannerTone
import com.vibeskoding.familiar.ui.system.component.NoticeAction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import android.provider.Settings as SystemSettings

/** The alerts of the app and the permission for them. [places] is what the panes of the shell draw now. */
internal class Notifications(
    private val services: AppServices,
    private val connections: () -> HostConnections,
    private val places: StateFlow<List<Destination>>,
) {
    private val platform get() = services.platform
    private val consents by lazy { NotifyConsents(platform.phoneState, platform.clock) }

    /** The clock also counts while the phone sleeps, so a night without a network is a long gap. */
    private val notifier by lazy {
        val tray = AndroidAlertTray { platform.context }
        Notifier(inputs(), tray, ToldWaits(platform.phoneState), SystemClock::elapsedRealtime)
    }

    /** Follows the sessions until it is cancelled. The sessions need the connections, which must be there already. */
    suspend fun run(): Unit = notifier.run()

    private fun inputs(): NotifierInputs {
        val decisions = services.approvals.pending()
        val isVisible = ScreenWatch { platform.context }.onScreen()
        return NotifierInputs(
            sessions = services.sessions.sessions(),
            decisions = decisions,
            onScreen = combine(isVisible, places, decisions) { visible, places, open ->
                if (visible) sessionsOn(places, open) else emptySet()
            },
            computers = reaches(connections().states()),
            lockScreenDetails = platform.settings.observe(Settings.lockScreenDetails),
        )
    }

    private fun reaches(states: Flow<Map<Long, ConnectionState>>): Flow<Map<Long, ComputerReach>> =
        combine(platform.computers.computers(), states) { saved, now ->
            saved.getOrNull().orEmpty().associate { computer ->
                computer.id to ComputerReach(computer.label, now[computer.id] is ConnectionState.Online)
            }
        }

    /** What happened while a computer was out of reach, and what the person misses without notifications. */
    @Composable
    fun Notices(modifier: Modifier) {
        val shown by places.collectAsStateWithLifecycle()
        Column(modifier) {
            if (Destination.Sessions in shown) AwayLines()
            PermissionNotice(NotifyPlace(shown.any(::isSession), Destination.Sessions in shown))
        }
    }

    /** The same words as in the notification (US-058.1), for each computer. */
    @Composable
    private fun AwayLines() {
        val summaries by notifier.summaries.collectAsStateWithLifecycle(initialValue = emptyMap())
        summaries.forEach { (computerId, summary) ->
            val text = awayText(LocalResources.current, summary)
            HideableLine(Banner(BannerTone.Info, listOf(summary.computer, text).joinToString(" · "))) {
                platform.scope.launch { notifier.putAway(computerId) }
            }
        }
    }

    @Composable
    private fun PermissionNotice(place: NotifyPlace) {
        val context = LocalContext.current
        var isAllowed by remember { mutableStateOf(mayNotify(context)) }
        // The person may come back from the settings of Android.
        LifecycleResumeEffect(Unit) {
            isAllowed = mayNotify(context)
            onPauseOrDispose { }
        }
        val request = rememberLauncherForActivityResult(RequestPermission()) { isAllowed = mayNotify(context) }
        val consent: NotifyConsent? by consents.current.collectAsStateWithLifecycle(initialValue = null)
        val known = consent ?: return
        when (promptOf(isAllowed, known, place, platform.clock.nowMillis())) {
            NotifyPrompt.Nothing -> Unit

            NotifyPrompt.Explain -> NotifyExplanation(
                onContinue = {
                    platform.scope.launch { consents.explained() }
                    request.launch(Manifest.permission.POST_NOTIFICATIONS)
                },
                onLater = { platform.scope.launch { consents.explained() } },
            )

            NotifyPrompt.Off -> {
                val turnOn = NoticeAction(stringResource(R.string.computers_notify_settings)) { openSettings(context) }
                HideableLine(Banner(BannerTone.Warning, stringResource(R.string.computers_notify_off), turnOn)) {
                    platform.scope.launch { consents.hide() }
                }
            }
        }
    }
}

/** Both the first session a person opens and the page to start one are the moment to explain (US-056.1). */
private fun isSession(place: Destination): Boolean = place is Destination.Chat || place == Destination.NewSession

/** The sessions whose conversation, terminal or open card is drawn. O(places * decisions), at most 3 places. */
internal fun sessionsOn(places: List<Destination>, open: List<PendingDecision>): Set<SessionRef> =
    places.mapNotNullTo(mutableSetOf()) { place ->
        when {
            place is Destination.Chat -> place.session
            place is Destination.Terminal -> place.session
            place is Destination.Decision -> open.find { it.id == place.id }?.session
            else -> null
        }
    }

private fun mayNotify(context: Context): Boolean =
    context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()

private fun openSettings(context: Context) {
    val settings = Intent(SystemSettings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(SystemSettings.EXTRA_APP_PACKAGE, context.packageName)
    context.startActivity(settings)
}
