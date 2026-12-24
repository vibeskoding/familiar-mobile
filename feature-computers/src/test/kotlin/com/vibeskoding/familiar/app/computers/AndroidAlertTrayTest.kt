package com.vibeskoding.familiar.app.computers

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.AppServicesOwner
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Platform
import com.vibeskoding.familiar.app.shell.PlaceLink
import com.vibeskoding.familiar.core.approval.DecisionKind
import com.vibeskoding.familiar.core.approval.PendingDecision
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.notify.AlertKind
import com.vibeskoding.familiar.core.notify.AwaySummary
import com.vibeskoding.familiar.core.notify.SessionAlert
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.approval.ApprovalDesk
import com.vibeskoding.familiar.host.fake.FakeApprovalDesk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.lang.reflect.Proxy
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val DENY = "Deny"
private const val OPEN = "Open"

/** An app whose only parts are the process scope and the open requests. */
@OptIn(ExperimentalCoroutinesApi::class)
class AlertApplication :
    Application(),
    AppServicesOwner {
    val desk = FakeApprovalDesk()
    var isReached = true

    private val answers = object : ApprovalDesk by desk {
        override suspend fun deny(decisionId: String): Outcome<Unit, HostError> =
            if (isReached) desk.deny(decisionId) else Outcome.Failure(HostError.Rejected("the request takes no answer"))
    }

    override val services: AppServices by lazy {
        val scope = CoroutineScope(UnconfinedTestDispatcher())
        val platform = only<Platform>(mapOf("getScope" to scope))
        only<AppServices>(mapOf("getPlatform" to platform, "getApprovals" to answers))
    }

    private inline fun <reified T : Any> only(parts: Map<String, Any>): T {
        val made = Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, _ ->
            parts[method.name] ?: error("${method.name} is not part of this test")
        }
        return made as T
    }
}

/** US-054 and US-055: what Android shows, on which channel, and what the buttons do. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = AlertApplication::class)
class AndroidAlertTrayTest {
    private val app = ApplicationProvider.getApplicationContext<AlertApplication>()
    private val manager = app.getSystemService(NotificationManager::class.java)
    private val tray = AndroidAlertTray { app }.also { it.clear() }
    private val session = SessionRef(1, checkNotNull(SessionId.parse("aaaaaaaa").getOrNull()))
    private val other = SessionRef(1, checkNotNull(SessionId.parse("bbbbbbbb").getOrNull()))
    private val approval = SessionAlert(session, AlertKind.Approval, "Desk", "Fix tests", "Bash", decisionId = "r1")

    private fun shown(): List<Notification> = manager.activeNotifications.map { it.notification }

    private fun show(alert: SessionAlert, rings: Boolean = true): Notification {
        tray.show(alert, rings)
        return shown().single()
    }

    private fun Notification.title() = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()

    private fun Notification.text() = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()

    private fun Notification.labels() = actions.orEmpty().map { it.title.toString() }

    private fun importanceOf(notification: Notification) =
        manager.getNotificationChannel(notification.channelId).importance

    @Test
    fun aRequestOffersDenyAndOpenAndNeverAllow() {
        val shown = show(approval)
        assertEquals("Desk · Fix tests", shown.title())
        assertEquals("Needs your approval: Bash", shown.text())
        assertEquals(listOf(DENY, OPEN), shown.labels())
        assertEquals(NotificationManager.IMPORTANCE_HIGH, importanceOf(shown))
        assertEquals(0, shown.flags and Notification.FLAG_AUTO_CANCEL, "it stays when the unlock fails")
    }

    @Test
    fun onlyAnApprovalCanBeDenied() {
        val kinds = listOf(AlertKind.Question, AlertKind.PlanReview, AlertKind.Waiting)
        kinds.forEach { assertEquals(listOf(OPEN), show(approval.copy(kind = it)).labels(), "$it") }
        assertEquals(listOf(OPEN), show(approval.copy(decisionId = null)).labels())
        listOf(AlertKind.Finished, AlertKind.Stopped).forEach { kind ->
            val ended = show(approval.copy(kind = kind, decisionId = null))
            assertTrue(ended.labels().isEmpty())
            assertEquals(NotificationManager.IMPORTANCE_DEFAULT, importanceOf(ended))
        }
    }

    @Test
    fun theLockScreenShowsNoDetailsUnlessThePersonWantsThem() {
        AlertKind.entries.forEach { kind ->
            val shown = show(approval.copy(kind = kind))
            assertEquals(Notification.VISIBILITY_PRIVATE, shown.visibility)
            val public = assertNotNull(shown.publicVersion)
            val words = listOfNotNull(public.title(), public.text()).joinToString(" ")
            listOf("Desk", "Fix tests", "Bash").forEach { assertFalse(it in words, "$kind: $words") }
        }
        assertEquals("A session needs you", show(approval).publicVersion?.title())
        val open = show(approval.copy(showsOnLockScreen = true))
        assertEquals(Notification.VISIBILITY_PUBLIC, open.visibility)
        assertNull(open.publicVersion)
    }

    @Test
    fun hiddenCharactersAreVisibleAndTheTextIsCutAtTwoLines() {
        val shown = show(approval.copy(name = "a\u202Eb", detail = "one\ntwo\nthree"))
        assertEquals("Desk · a\\u202Eb", shown.title())
        assertEquals("Needs your approval: one\ntwo…", shown.text())
        assertEquals("one\ntwo", twoLines("one\ntwo"))
        assertEquals("", twoLines(" \n "))
        assertEquals("x".repeat(160), twoLines("x".repeat(160)))
        assertEquals("x".repeat(160) + "…", twoLines("x".repeat(161)))
        assertEquals("x".repeat(159) + "…", twoLines("x".repeat(159) + "\uD83D\uDE00"), "no half of an emoji")
    }

    @Test
    fun aQuietChangeReplacesTheSameNotificationWithoutASound() {
        assertEquals(Notification.GROUP_ALERT_CHILDREN, show(approval).groupAlertBehavior)
        assertEquals(Notification.GROUP_ALERT_SUMMARY, show(approval, rings = false).groupAlertBehavior)
    }

    @Test
    fun openLeadsToTheSessionAndThenItsCard() {
        val places = { alert: SessionAlert ->
            PlaceLink.placesOf(shadowOf(show(alert).contentIntent).savedIntent)
        }
        assertEquals(listOf(Destination.Chat(session), Destination.Decision("r1")), places(approval))
        assertEquals(listOf<Destination>(Destination.Chat(session)), places(approval.copy(decisionId = null)))
    }

    @Test
    fun alertsOfAComputerAreOneGroupAsLongAsThereAreTwo() {
        val finished = SessionAlert(other, AlertKind.Finished, "Desk")
        tray.show(approval, rings = true)
        tray.show(finished, rings = true)
        tray.group(1, listOf(finished, approval))
        val summary = shown().single { it.flags and Notification.FLAG_GROUP_SUMMARY != 0 }
        assertEquals(setOf(summary.group), shown().map { it.group }.toSet())
        assertEquals("2 sessions", summary.text())
        assertEquals(NotificationManager.IMPORTANCE_HIGH, importanceOf(summary))
        tray.takeAway(other)
        tray.group(1, emptyList())
        assertEquals(listOf("Desk · Fix tests"), shown().map { it.title() })
    }

    @Test
    fun aGapIsToldQuietlyWithTheWayToTheList() {
        tray.summary(1, AwaySummary("Desk", finished = 2, waiting = 1))
        val shown = shown().single()
        assertEquals("While you were away: 2 done, 1 needs you", shown.text())
        assertEquals(listOf("Show"), shown.labels())
        assertEquals(NotificationManager.IMPORTANCE_LOW, importanceOf(shown))
        tray.summary(1, null)
        assertTrue(shown().isEmpty())
        val all = AwaySummary("Desk", finished = 1, stopped = 2, waiting = 3)
        assertEquals("While you were away: 1 done, 2 failed or stopped, 3 need you", awayText(app.resources, all))
    }

    @Test
    @Config(qualifiers = "in")
    fun theWordsAreTranslated() {
        assertEquals("Perlu persetujuan Anda: Bash", show(approval).text())
    }

    @Test
    fun clearTakesOnlyTheAlertsAway() {
        tray.show(approval, rings = true)
        val foreign = Notification.Builder(app, AlertChannel.Connection.id)
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .build()
        manager.notify(1, foreign)
        tray.clear()
        assertEquals(listOf<String?>(null), manager.activeNotifications.map { it.tag })
    }

    @Test
    fun everyChannelExists() {
        val expected = mapOf(
            "needs_you" to NotificationManager.IMPORTANCE_HIGH,
            "finished" to NotificationManager.IMPORTANCE_DEFAULT,
            "stopped" to NotificationManager.IMPORTANCE_DEFAULT,
            "connection" to NotificationManager.IMPORTANCE_LOW,
            "background_connection" to NotificationManager.IMPORTANCE_MIN,
        )
        assertEquals(expected, manager.notificationChannels.associate { it.id to it.importance })
    }

    private fun press(notification: Notification, label: String) {
        notification.actions.single { it.title.toString() == label }.actionIntent.send()
        ShadowLooper.idleMainLooper()
    }

    @Test
    fun denyReachesTheRequestOnceAndAFailureIsSaid() {
        val notification = show(approval.copy(decisionId = "r7"))
        app.desk.current.value = listOf(PendingDecision("r7", session, DecisionKind.Approval, "Bash", 0))
        press(notification, DENY)
        press(notification, DENY)
        assertEquals(listOf("r7"), app.desk.denied)
        assertEquals(1, shown().size, "the second press says nothing")
    }

    @Test
    fun aDenyThatDoesNotArriveIsSaid() {
        val notification = show(approval.copy(decisionId = "r8"))
        app.isReached = false
        press(notification, DENY)
        assertTrue(shown().any { it.title() == "Not denied" })
        app.isReached = true
        press(notification, DENY)
        assertEquals(listOf("r8"), app.desk.denied, "it can be pressed again")
    }

    @Test
    fun onlyThisAppReachesTheReceiver() {
        val flags = PackageManager.PackageInfoFlags.of(PackageManager.GET_RECEIVERS.toLong())
        val context: Context = app
        val receivers = context.packageManager.getPackageInfo(context.packageName, flags).receivers.orEmpty()
        assertFalse(receivers.single { it.name == DenyReceiver::class.java.name }.exported)
    }

    @Test
    fun aSessionIsOnScreenWithItsChatItsTerminalOrItsCard() {
        val open = listOf(PendingDecision("r1", other, DecisionKind.Approval, "Bash", 0))
        assertEquals(setOf(session), sessionsOn(listOf(Destination.Sessions, Destination.Chat(session)), open))
        assertEquals(setOf(session), sessionsOn(listOf(Destination.Terminal(session)), open))
        assertEquals(setOf(other), sessionsOn(listOf(Destination.Decision("r1")), open))
        assertTrue(sessionsOn(listOf(Destination.Decision("gone"), Destination.Settings), open).isEmpty())
    }
}
