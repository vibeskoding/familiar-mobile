package com.vibeskoding.familiar.core.session

import kotlin.test.Test
import kotlin.test.assertEquals

class SessionBoardTest {
    private fun job(id: String, state: String, startedAt: Long? = null) =
        SessionRow(id = id, kind = SessionRow.KIND_BACKGROUND, state = state, startedAt = startedAt)

    private fun open(status: String? = null, waitingFor: String? = null, pid: Long? = 7) =
        SessionRow(kind = "interactive", status = status, waitingFor = waitingFor, pid = pid)

    @Test
    fun aBackgroundSessionKeepsItsState() {
        assertEquals(SessionActivity.NeedsYou, activityOf(job("a", "blocked")))
        assertEquals(SessionActivity.Working, activityOf(job("a", "working")))
        assertEquals(SessionActivity.Done, activityOf(job("a", "done")))
        assertEquals(SessionActivity.Stopped, activityOf(job("a", "failed")))
        assertEquals(SessionActivity.Stopped, activityOf(job("a", "new-thing")))
    }

    @Test
    fun aSessionOpenOnTheComputerIsReadByItsActivity() {
        assertEquals(SessionActivity.Working, activityOf(open(status = "busy")))
        assertEquals(SessionActivity.NeedsYou, activityOf(open(status = "waiting")))
        assertEquals(SessionActivity.NeedsYou, activityOf(open(waitingFor = "permission prompt")))
        assertEquals(SessionActivity.OpenOnComputer, activityOf(open(status = "idle")))
        assertEquals(SessionActivity.OpenOnComputer, activityOf(open(status = "new-thing")))
    }

    @Test
    fun withoutAProcessItIsASavedConversation() {
        assertEquals(SessionActivity.Saved, activityOf(open(status = "busy", pid = null)))
        assertEquals(SessionActivity.Saved, activityOf(open(status = "waiting", pid = 0)))
        assertEquals(SessionActivity.Interrupted, activityOf(SessionRow(endState = "interrupted")))
    }

    @Test
    fun aLiveProcessIsReadByWhatItDoesNowAndNotByItsLastTurn() {
        listOf("failed", "done", "waiting", "interrupted").forEach { ended ->
            val busy = open(status = "busy").copy(endState = ended)
            assertEquals(SessionActivity.Working, activityOf(busy), ended)
            assertEquals(
                SessionActivity.OpenOnComputer,
                activityOf(open(status = "idle").copy(endState = ended)),
                ended,
            )
        }
        assertEquals(SessionActivity.Stopped, activityOf(open(pid = null).copy(endState = "failed")))
    }
}
