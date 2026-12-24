package com.vibeskoding.familiar.core.notify

import com.vibeskoding.familiar.core.approval.DecisionKind
import com.vibeskoding.familiar.core.approval.PendingDecision
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val DESK = 1L
private const val LAPTOP = 2L

/** US-054, US-055 and US-058: which alerts stand, which make a sound, and what a gap leaves behind. */
class AlertRulesTest {
    private val working = SessionRow(kind = "background", state = "working", status = "busy", pid = 7)
    private val waiting = working.copy(status = "waiting", waitingFor = "permission")
    private val done = SessionRow(kind = "background", state = "done")
    private val failed = SessionRow(kind = "background", state = "failed")
    private val a = ref("a")
    private val b = ref("b")
    private val c = ref("c")

    private fun ref(id: String, computer: Long = DESK) =
        SessionRef(computer, checkNotNull(SessionId.parse(id.repeat(8)).getOrNull()))

    private fun request(id: String, session: SessionRef, kind: DecisionKind = DecisionKind.Approval) =
        PendingDecision(id, session, kind, "Run $id", receivedAtMillis = 0)

    /** The rules and the clock; a computer is online unless it says otherwise. */
    private inner class Phone {
        var state = AlertState.startingWith(emptyMap())
        var nowMs = 1_000_000L
        val rows = mutableMapOf<SessionRef, SessionRow>()
        val online = mutableMapOf(DESK to true, LAPTOP to true)
        var decisions = emptyList<PendingDecision>()
        var onScreen = emptySet<SessionRef>()

        val alerts get() = state.board.alerts
        val loud get() = state.loud

        fun look(afterMs: Long = 0) {
            nowMs += afterMs
            val entries = rows.map { (ref, row) -> SessionEntry(ref, "Computer ${ref.computerId}", row) }
            val computers = online.mapValues { (id, isOnline) -> ComputerReach("Computer $id", isOnline) }
            state = state.after(AlertSituation(entries, decisions, onScreen, computers), nowMs)
        }

        fun see(vararg now: Pair<SessionRef, SessionRow>, afterMs: Long = 10_000) {
            rows += now
            look(afterMs)
        }
    }

    /** A phone whose first readings are long over. */
    private fun phone(vararg rows: Pair<SessionRef, SessionRow>) = Phone().apply {
        see(*rows)
        look(CATCH_UP.inWholeMilliseconds)
    }

    @Test
    fun aRequestIsToldAtOnceWithItsCard() {
        val phone = phone(a to working.copy(name = "Tests"))
        phone.decisions = listOf(request("r1", a))
        phone.look()
        val expected = SessionAlert(a, AlertKind.Approval, "Computer 1", "Tests", "Run r1", "r1")
        assertEquals(mapOf(a to expected), phone.alerts)
        assertEquals(setOf(a), phone.loud)
        phone.look(afterMs = 10_000)
        assertEquals(setOf(a), phone.alerts.keys)
        assertTrue(phone.loud.isEmpty(), "the same request sounds once")
    }

    @Test
    fun everyKindOfRequestKeepsItsKind() {
        val phone = phone(a to working, b to working, c to working)
        phone.decisions = listOf(
            request("r1", a, DecisionKind.Approval),
            request("r2", b, DecisionKind.Question),
            request("r3", c, DecisionKind.PlanReview),
        )
        phone.look()
        val kinds = listOf(a, b, c).map { phone.alerts[it]?.kind }
        assertEquals(listOf(AlertKind.Approval, AlertKind.Question, AlertKind.PlanReview), kinds)
    }

    @Test
    fun aRequestOfAnUnlistedSessionNamesItsComputer() {
        val phone = phone()
        phone.decisions = listOf(request("r1", a))
        phone.look()
        assertEquals("Computer 1", phone.alerts[a]?.computer)
        assertNull(phone.alerts[a]?.name)
    }

    @Test
    fun aRequestOnAWaitingSessionIsTheSameNews() {
        val phone = phone(a to working)
        phone.see(a to waiting)
        assertEquals(AlertKind.Waiting, phone.alerts[a]?.kind)
        assertEquals("permission", phone.alerts[a]?.detail)
        assertEquals(setOf(a), phone.loud)
        phone.decisions = listOf(request("r1", a))
        phone.look(afterMs = 10_000)
        assertEquals("r1", phone.alerts[a]?.decisionId)
        assertTrue(phone.loud.isEmpty())
    }

    @Test
    fun anAnswerTakesTheAlertAwayWhileTheListStillSaysWaiting() {
        val phone = phone(a to working)
        phone.decisions = listOf(request("r1", a))
        phone.see(a to waiting)
        phone.decisions = emptyList()
        phone.look()
        assertTrue(phone.alerts.isEmpty())
        assertEquals(phone.nowMs + AFTER_ANSWER.inWholeMilliseconds, phone.state.nextMs)
        phone.look(afterMs = AFTER_ANSWER.inWholeMilliseconds - 1)
        assertTrue(phone.alerts.isEmpty())
        phone.look(afterMs = 1)
        assertEquals(AlertKind.Waiting, phone.alerts[a]?.kind, "it still waits: the dialog on the computer is open")
        assertTrue(phone.loud.isEmpty(), "but it is the wait that was told")
        assertNull(phone.state.nextMs)
    }

    @Test
    fun theNextRequestOfASessionSoundsAgainAndTheOldestStands() {
        val phone = phone(a to working)
        phone.decisions = listOf(request("r1", a), request("r2", a))
        phone.look()
        assertEquals("r1", phone.alerts[a]?.decisionId)
        phone.decisions = listOf(request("r2", a))
        phone.look(afterMs = 20_000)
        assertEquals("r2", phone.alerts[a]?.decisionId)
        assertEquals(setOf(a), phone.loud)
    }

    @Test
    fun aNewWaitSoundsAlsoRightAfterTheLastOne() {
        val phone = phone(a to working, b to working)
        phone.decisions = listOf(request("r1", a), request("r2", b))
        phone.look()
        assertEquals(setOf(a, b), phone.loud)
        phone.decisions = listOf(request("r2", b))
        phone.look(afterMs = 1_000)
        phone.decisions = listOf(request("r2", b), request("r3", a))
        phone.look(afterMs = 1_000)
        assertEquals(setOf(a), phone.loud, "the wait of the other session goes on")
    }

    @Test
    fun aWaitWithoutACardSoundsAgainOnlyAfterItEnded() {
        val phone = phone(a to working)
        phone.see(a to waiting)
        phone.see(a to waiting.copy(waitingFor = "input"))
        assertTrue(phone.loud.isEmpty())
        phone.see(a to working, afterMs = 1_000)
        phone.see(a to waiting, afterMs = 1_000)
        assertEquals(setOf(a), phone.loud)
    }

    @Test
    fun aNewConnectionTellsTheSameRequestQuietly() {
        val phone = phone(a to working)
        phone.decisions = listOf(request("r1", a))
        phone.look()
        phone.decisions = emptyList()
        phone.online[DESK] = false
        phone.look(afterMs = 60_000)
        phone.decisions = listOf(request("r1", a))
        phone.online[DESK] = true
        phone.look(afterMs = 60_000)
        assertEquals(setOf(a), phone.alerts.keys)
        assertTrue(phone.loud.isEmpty())
    }

    @Test
    fun aRestartOfTheAppTellsTheSameWaitQuietlyAndANewOneAloud() {
        val before = phone(a to working, b to working)
        before.decisions = listOf(request("r1", a))
        before.see(b to waiting)
        val after = Phone()
        after.state = AlertState.startingWith(before.state.told)
        after.look()
        after.decisions = listOf(request("r1", a))
        after.see(a to working, b to waiting)
        assertEquals(setOf(a, b), after.alerts.keys)
        assertTrue(after.loud.isEmpty())
        after.decisions = listOf(request("r2", a))
        after.look()
        assertEquals(setOf(a), after.loud)
    }

    @Test
    fun aSessionOnScreenHasNoAlertUntilThePersonLeavesIt() {
        val phone = phone(a to working, b to working)
        phone.onScreen = setOf(a)
        phone.decisions = listOf(request("r1", a), request("r2", b))
        phone.look()
        assertEquals(setOf(b), phone.alerts.keys)
        phone.onScreen = emptySet()
        phone.look(afterMs = 10_000)
        assertEquals(setOf(a, b), phone.alerts.keys)
        assertEquals(setOf(a), phone.loud)
    }

    @Test
    fun onlyASessionThatWasActiveCanFinish() {
        val phone = phone(a to working, b to waiting, c to done)
        phone.see(a to done, b to failed)
        assertEquals(AlertKind.Finished, phone.alerts[a]?.kind)
        assertEquals(AlertKind.Stopped, phone.alerts[b]?.kind)
        assertNull(phone.alerts[c], "a first list tells no old news")
        assertEquals(setOf(a, b), phone.loud)
        phone.look(afterMs = 10_000)
        assertEquals(setOf(a, b), phone.alerts.keys)
        assertTrue(phone.loud.isEmpty())
    }

    @Test
    fun statesWithoutAChannelAreNotTold() {
        val quiet = listOf(
            SessionRow(kind = "background", state = "new-thing"),
            SessionRow(kind = "background", state = "new-thing", pid = 9),
            SessionRow(endState = "interrupted"),
            SessionRow(rewoundTo = "other"),
            SessionRow(),
        )
        quiet.forEach { row ->
            val phone = phone(a to working)
            phone.see(a to row)
            assertTrue(phone.alerts.isEmpty(), "$row")
        }
    }

    @Test
    fun aSessionInThePanelOfTheEditorIsInFrontOfThePersonAlready() {
        val phone = phone(a to working, b to working)
        phone.see(a to waiting.copy(inPanel = true), b to waiting.copy(inOtherWindow = true))
        assertTrue(phone.alerts.isEmpty())
    }

    @Test
    fun anEndIsOldOnceTheSessionIsSeenWorksAgainOrIsGone() {
        listOf<Phone.() -> Unit>(
            {
                onScreen = setOf(a)
                look()
                onScreen = emptySet()
            },
            { see(a to working) },
            { rows -= a },
        ).forEach { change ->
            val phone = phone(a to working)
            phone.see(a to done)
            assertEquals(setOf(a), phone.alerts.keys)
            phone.change()
            phone.look()
            assertTrue(phone.alerts.isEmpty())
        }
    }

    @Test
    fun quickChangesOfASessionSoundOnceButANeedAlwaysDoes() {
        val phone = phone(a to working)
        phone.see(a to done)
        assertEquals(setOf(a), phone.loud)
        phone.see(a to working, afterMs = 1_000)
        phone.see(a to done, afterMs = COALESCE.inWholeMilliseconds - 1_001)
        assertEquals(setOf(a), phone.alerts.keys)
        assertTrue(phone.loud.isEmpty())
        phone.decisions = listOf(request("r1", a))
        phone.look()
        assertEquals(setOf(a), phone.loud)
    }

    @Test
    fun aSoundIsAllowedAgainAfterTheCoalescingTime() {
        val phone = phone(a to working)
        phone.see(a to done)
        phone.see(a to working, afterMs = 1_000)
        phone.see(a to done, afterMs = COALESCE.inWholeMilliseconds - 1_000)
        assertEquals(setOf(a), phone.loud)
    }

    @Test
    fun fiveEndsWithinTenSecondsAreFiveAlertsInOneGroup() {
        val sessions = listOf("a", "b", "c", "d", "e").map(::ref)
        val phone = phone(*sessions.map { it to working }.toTypedArray(), ref("f", LAPTOP) to working)
        sessions.forEach { phone.see(it to done, afterMs = 2_000) }
        phone.see(ref("f", LAPTOP) to done, afterMs = 0)
        assertEquals(6, phone.alerts.size)
        assertEquals(mapOf(DESK to 5), phone.state.board.groups.mapValues { it.value.size })
    }

    /** Leaves for [gapMs], in which [changes] happen on the computer. */
    private fun Phone.leaveFor(gapMs: Long, vararg changes: Pair<SessionRef, SessionRow>) {
        online[DESK] = false
        look(afterMs = 10_000)
        online[DESK] = true
        look(afterMs = gapMs)
        see(*changes, afterMs = 1_000)
    }

    @Test
    fun aLongGapEndsInOneSummaryAndTheAlertsThatStillMatter() {
        val phone = phone(a to working, b to working, c to working)
        phone.leaveFor(SHORT_GAP.inWholeMilliseconds + 1, a to done, b to done, c to waiting)
        val summary = AwaySummary("Computer 1", finished = 2, waiting = 1)
        assertEquals(mapOf(DESK to summary), phone.state.board.summaries)
        assertEquals(setOf(c), phone.alerts.keys)
        phone.look(afterMs = CATCH_UP.inWholeMilliseconds)
        assertEquals(setOf(c), phone.alerts.keys, "what the summary told does not come back")
        assertEquals(setOf(DESK), phone.state.board.summaries.keys)
        phone.state = phone.state.withoutSummary(DESK)
        phone.look(afterMs = 1_000)
        assertTrue(phone.state.board.summaries.isEmpty())
    }

    @Test
    fun aGapOfFiveMinutesOrLessMakesNoSummary() {
        val phone = phone(a to working, b to working)
        phone.leaveFor(SHORT_GAP.inWholeMilliseconds, a to done, b to done)
        assertTrue(phone.state.board.summaries.isEmpty())
        assertEquals(setOf(a, b), phone.alerts.keys)
    }

    @Test
    fun noEventMakesNothingAndOneEventIsItsOwnAlert() {
        val quiet = phone(a to working, b to waiting)
        quiet.leaveFor(SHORT_GAP.inWholeMilliseconds * 2)
        assertTrue(quiet.state.board.summaries.isEmpty())
        val one = phone(a to working, b to waiting)
        one.leaveFor(SHORT_GAP.inWholeMilliseconds * 2, a to failed)
        assertTrue(one.state.board.summaries.isEmpty())
        assertEquals(AlertKind.Stopped, one.alerts[a]?.kind)
    }

    @Test
    fun aGapOfTwoComputersMakesTwoSummaries() {
        val d = ref("d", LAPTOP)
        val e = ref("e", LAPTOP)
        val phone = phone(a to working, b to working, d to working, e to working)
        phone.online[LAPTOP] = false
        phone.leaveFor(SHORT_GAP.inWholeMilliseconds * 2, a to done, b to done)
        phone.online[LAPTOP] = true
        phone.look()
        phone.see(d to done, e to failed)
        val expected = mapOf(
            DESK to AwaySummary("Computer 1", finished = 2),
            LAPTOP to AwaySummary("Computer 2", finished = 1, stopped = 1),
        )
        assertEquals(expected, phone.state.board.summaries)
    }

    @Test
    fun theFirstReadingAfterTheStartOfTheAppIsACatchUpToo() {
        val phone = Phone()
        phone.online[DESK] = false
        phone.see(a to working, b to working, c to waiting)
        phone.online[DESK] = true
        phone.look()
        phone.see(a to done, b to done, afterMs = 1_000)
        assertEquals(AwaySummary("Computer 1", finished = 2), phone.state.board.summaries[DESK])
    }

    @Test
    fun aRemovedComputerTakesItsAlertsAlong() {
        val phone = phone(a to working, b to working)
        phone.leaveFor(SHORT_GAP.inWholeMilliseconds * 2, a to done, b to done)
        phone.online -= DESK
        phone.rows.clear()
        phone.look()
        assertEquals(AlertBoard(), phone.state.board)
        assertTrue(phone.state.told.isEmpty())
    }
}
