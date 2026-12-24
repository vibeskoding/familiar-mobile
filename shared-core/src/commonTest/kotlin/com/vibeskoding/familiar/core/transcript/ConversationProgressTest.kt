package com.vibeskoding.familiar.core.transcript

import com.vibeskoding.familiar.core.session.ContextUse
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.session.TurnState
import kotlin.test.Test
import kotlin.test.assertEquals

private const val AT = 1_000L
private const val PID = 7L

class ConversationProgressTest {
    private fun after(vararg signals: ConversationSignal) = ConversationProgress().after(signals.toList())

    private val working = after(ConversationSignal.Prompted(AT))
    private val calling = working.after(listOf(ConversationSignal.Called(AT, "a", ToolKind.Run)))
    private val ended = working.after(listOf(ConversationSignal.Ended(AT)))

    private fun row(status: String? = "idle", state: String? = null, pid: Long? = PID, kind: String? = "interactive") =
        SessionRow(sessionId = "s", status = status, state = state, pid = pid, kind = kind)

    @Test
    fun aTurnRunsFromTheMessageToItsEnd() {
        assertEquals(TurnPhase.Unsaid, ConversationProgress().phase)
        assertEquals(TurnPhase.Running, working.phase)
        assertEquals(setOf("a"), calling.openCalls.keys)
        assertEquals(TurnPhase.Ended, ended.phase)
        assertEquals(TurnPhase.Unsaid, working.after(listOf(ConversationSignal.Wrote(AT))).phase)
    }

    @Test
    fun anAnswerClosesOnlyItsOwnCallAndTheEndClosesAll() {
        val two = calling.after(listOf(ConversationSignal.Called(AT, "b", ToolKind.Run)))
        assertEquals(setOf("b"), two.after(listOf(ConversationSignal.Answered(AT, "a"))).openCalls.keys)
        assertEquals(two.openCalls, two.after(listOf(ConversationSignal.Answered(AT, "other"))).openCalls)
        assertEquals(emptyMap(), two.after(listOf(ConversationSignal.Ended(AT))).openCalls)
    }

    @Test
    fun theContextIsTheLastOneSaidAndUnknownAfterACompaction() {
        val use = ContextUse(10L, 200L)
        val filled = after(ConversationSignal.Filled(AT, ContextUse(1L, 200L)), ConversationSignal.Filled(null, use))
        assertEquals(use, filled.context)
        assertEquals(AT, filled.lastAtMillis)
        assertEquals(use, filled.after(listOf(ConversationSignal.Prompted(AT))).context)
        assertEquals(null, filled.after(listOf(ConversationSignal.Filled(AT, use = null))).context)
    }

    @Test
    fun nothingIsProvenWithoutARowOrForASavedConversation() {
        assertEquals(TurnState.Unknown, turnStateOf(null, ended))
        assertEquals(TurnState.Unknown, turnStateOf(row(status = null, pid = null, kind = null), ended))
    }

    @Test
    fun aWaitingRowWinsOverTheConversation() {
        val blocked = row(state = "blocked", kind = SessionRow.KIND_BACKGROUND)
        val waiting = listOf(
            row(status = "waiting"),
            row().copy(waitingFor = "x"),
            blocked.copy(waitingFor = "permission prompt"),
            blocked.copy(status = "waiting"),
            blocked.copy(status = "busy"),
            blocked.copy(status = "IDLE"),
            blocked.copy(status = ""),
            blocked.copy(status = null),
            blocked.copy(pid = null),
            blocked.copy(pid = 0L),
        )
        for (row in waiting) {
            assertEquals(TurnState.WaitingForPerson, turnStateOf(row, ended), "$row")
            assertEquals(TurnState.WaitingForPerson, turnStateOf(row, null), "$row")
        }
    }

    @Test
    fun aBlockedIdleRowThatNamesNothingTakesAMessageUnlessTheConversationWentOn() {
        for (kind in listOf(SessionRow.KIND_BACKGROUND, "interactive")) {
            val blocked = row(state = "blocked", kind = kind)
            for (idle in listOf(blocked, blocked.copy(waitingFor = ""))) {
                assertEquals(TurnState.Idle, turnStateOf(idle, null))
                assertEquals(TurnState.Idle, turnStateOf(idle, ended))
                assertEquals(TurnState.Working, turnStateOf(idle, working))
                assertEquals(TurnState.Unknown, turnStateOf(idle, calling))
            }
        }
    }

    @Test
    fun aBusyRowWorks() {
        assertEquals(TurnState.Working, turnStateOf(row(status = "busy"), ended))
        assertEquals(TurnState.Working, turnStateOf(row(state = "working"), null))
    }

    @Test
    fun anIdleRowIsIdleUnlessTheConversationWentOn() {
        assertEquals(TurnState.Idle, turnStateOf(row(), null))
        assertEquals(TurnState.Idle, turnStateOf(row(), ended))
        assertEquals(TurnState.Idle, turnStateOf(row().copy(inPanel = true), ended))
        assertEquals(TurnState.Working, turnStateOf(row(), working))
        // The call may wait for a permission that the list does not show yet.
        assertEquals(TurnState.Unknown, turnStateOf(row(), calling))
    }

    @Test
    fun aTurnOfAnEarlierProcessIsOver() {
        assertEquals(TurnState.Idle, turnStateOf(row().copy(startedAt = AT + 1), calling))
        assertEquals(TurnState.Unknown, turnStateOf(row().copy(startedAt = AT), calling))
    }

    @Test
    fun aJobThatEndedTakesAMessage() {
        val job = row(status = null, state = "done", pid = null, kind = SessionRow.KIND_BACKGROUND)
        assertEquals(TurnState.Idle, turnStateOf(job, calling))
        assertEquals(TurnState.Idle, turnStateOf(job.copy(state = "stopped"), null))
    }

    @Test
    fun aTurnLastsFromItsFirstMessageToItsEnd() {
        val later = after(
            ConversationSignal.Prompted(AT),
            ConversationSignal.Called(AT + 1, "a", ToolKind.Run),
            ConversationSignal.Prompted(AT + 2),
        )
        assertEquals(RunningTurn(AT), later.turn)
        assertEquals(null, later.after(listOf(ConversationSignal.Ended(AT + 3))).turn)
        val next = later.after(listOf(ConversationSignal.Ended(AT + 3), ConversationSignal.Prompted(AT + 4)))
        assertEquals(RunningTurn(AT + 4), next.turn)
        assertEquals(null, after(ConversationSignal.Called(AT, "a", ToolKind.Run)).turn)
    }

    @Test
    fun theTokensOfAMessageAreCountedOnce() {
        fun spent(id: String, tokens: Long) = ConversationSignal.Spent(AT, id, tokens)
        val spent = listOf(spent("m1", 5), spent("m1", 9), spent("m1", 9), spent("m2", 4))
        assertEquals(13L, after(ConversationSignal.Prompted(AT)).after(spent).turn?.tokens)
        assertEquals(null, after(spent("m1", 5)).turn)
    }
}
