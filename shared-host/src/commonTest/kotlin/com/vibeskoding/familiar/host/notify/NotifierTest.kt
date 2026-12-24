package com.vibeskoding.familiar.host.notify

import com.vibeskoding.familiar.core.approval.DecisionKind
import com.vibeskoding.familiar.core.approval.PendingDecision
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.notify.AwaySummary
import com.vibeskoding.familiar.core.notify.ComputerReach
import com.vibeskoding.familiar.core.notify.SessionAlert
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.host.fake.InMemoryPhoneState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val DESK = 1L

/** The tray follows the rules, and what did not change is not touched again. */
@OptIn(ExperimentalCoroutinesApi::class)
class NotifierTest {
    private class Tray : AlertTray {
        val calls = mutableListOf<String>()

        fun take(): List<String> = calls.toList().also { calls.clear() }

        override fun clear() {
            calls += "clear"
        }

        override fun show(alert: SessionAlert, rings: Boolean) {
            calls += "show ${alert.session.sessionId.value.first()} ${alert.kind}${if (rings) " rings" else ""}"
        }

        override fun takeAway(session: SessionRef) {
            calls += "away ${session.sessionId.value.first()}"
        }

        override fun group(computerId: Long, alerts: List<SessionAlert>) {
            calls += "group $computerId ${alerts.size}"
        }

        override fun summary(computerId: Long, summary: AwaySummary?) {
            calls += "summary $computerId ${summary?.finished}"
        }
    }

    private val tray = Tray()
    private val waits = ToldWaits(InMemoryPhoneState())
    private val sessions = MutableStateFlow(emptyList<SessionEntry>())
    private val decisions = MutableStateFlow(emptyList<PendingDecision>())
    private val onScreen = MutableStateFlow(emptySet<SessionRef>())
    private val computers = MutableStateFlow(mapOf(DESK to ComputerReach("Desk", isOnline = true)))
    private val details = MutableStateFlow(false)
    private val working = SessionRow(kind = "background", state = "working", status = "busy", pid = 7)
    private val waiting = working.copy(status = "waiting")
    private val done = SessionRow(kind = "background", state = "done")
    private val a = ref("a")
    private val b = ref("b")

    private fun ref(id: String) = SessionRef(DESK, checkNotNull(SessionId.parse(id.repeat(8)).getOrNull()))

    private fun list(vararg rows: Pair<SessionRef, SessionRow>) = rows.map { SessionEntry(it.first, "Desk", it.second) }

    private fun request(session: SessionRef) = PendingDecision("r1", session, DecisionKind.Approval, "Bash", 0)

    private fun TestScope.start(list: Flow<List<SessionEntry>> = sessions): Notifier {
        val inputs = NotifierInputs(list, decisions, onScreen, computers, details)
        val notifier = Notifier(inputs, tray, waits) { currentTime }
        backgroundScope.launch { notifier.run() }
        advanceTimeBy(1.minutes)
        assertEquals(listOf("clear"), tray.take())
        return notifier
    }

    @Test
    fun onlyTheAlertThatChangedIsTouched() = runTest {
        sessions.value = list(a to working, b to working)
        start()
        decisions.value = listOf(request(a))
        runCurrent()
        assertEquals(listOf("show a Approval rings"), tray.take())
        sessions.value = list(a to working, b to done)
        runCurrent()
        assertEquals(listOf("show b Finished rings", "group 1 2"), tray.take())
        onScreen.value = setOf(b)
        runCurrent()
        assertEquals(listOf("away b", "group 1 0"), tray.take())
    }

    @Test
    fun aRequestIsToldWhileNoListWasReadYet() = runTest {
        start(emptyFlow())
        decisions.value = listOf(request(a))
        runCurrent()
        assertEquals(listOf("show a Approval rings"), tray.take())
    }

    @Test
    fun anAnsweredRequestLeavesAtOnceAndAWaitThatStaysIsToldLater() = runTest {
        sessions.value = list(a to working)
        start()
        decisions.value = listOf(request(a))
        sessions.value = list(a to waiting)
        runCurrent()
        tray.take()
        decisions.value = emptyList()
        runCurrent()
        assertEquals(listOf("away a"), tray.take())
        advanceTimeBy(11.seconds)
        assertTrue(tray.take().isEmpty())
        advanceTimeBy(2.seconds)
        assertEquals(listOf("show a Waiting"), tray.take())
    }

    @Test
    fun theLockScreenChoiceAppliesToAnAlertThatStandsWithoutASound() = runTest {
        sessions.value = list(a to working)
        start()
        decisions.value = listOf(request(a))
        runCurrent()
        tray.take()
        details.value = true
        runCurrent()
        assertEquals(listOf("show a Approval"), tray.take())
    }

    @Test
    fun aRestartShowsTheSameWaitWithoutASound() = runTest {
        sessions.value = list(a to working)
        decisions.value = listOf(request(a))
        val first = Notifier(NotifierInputs(sessions, decisions, onScreen, computers, details), tray, waits) { 0L }
        val process = launch { first.run() }
        runCurrent()
        process.cancel()
        assertEquals(listOf("clear", "show a Approval rings"), tray.take())
        val second = Notifier(NotifierInputs(sessions, decisions, onScreen, computers, details), tray, waits) { 0L }
        backgroundScope.launch { second.run() }
        runCurrent()
        assertEquals(listOf("clear", "show a Approval"), tray.take())
    }

    @Test
    fun aSummaryStandsUntilItIsPutAway() = runTest {
        sessions.value = list(a to working, b to working)
        val notifier = start()
        val desk = computers.value
        computers.value = mapOf(DESK to ComputerReach("Desk", isOnline = false))
        advanceTimeBy(6.minutes)
        computers.value = desk
        runCurrent()
        sessions.value = list(a to done, b to done)
        runCurrent()
        assertEquals(listOf("summary 1 2"), tray.take())
        assertEquals(mapOf(DESK to AwaySummary("Desk", finished = 2)), notifier.summaries.first())
        notifier.putAway(DESK)
        runCurrent()
        assertEquals(listOf("summary 1 null"), tray.take())
        assertTrue(notifier.summaries.first().isEmpty())
    }
}
