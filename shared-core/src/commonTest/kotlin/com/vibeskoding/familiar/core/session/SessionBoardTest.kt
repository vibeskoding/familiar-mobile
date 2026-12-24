package com.vibeskoding.familiar.core.session

import kotlin.test.Test
import kotlin.test.assertEquals

class SessionBoardTest {
    private fun job(id: String, state: String, startedAt: Long? = null) =
        SessionRow(id = id, kind = SessionRow.KIND_BACKGROUND, state = state, startedAt = startedAt)

    private fun open(status: String? = null, waitingFor: String? = null, pid: Long? = 7) =
        SessionRow(kind = "interactive", status = status, waitingFor = waitingFor, pid = pid)

    private fun ids(rows: List<SessionRow>) =
        sessionBoard(rows).associate { it.section to it.cards.map { card -> card.row.id } }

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
    fun theLongestWaitComesFirstAndElsewhereTheNewest() {
        val rows = listOf(
            job("wait-new", "blocked", 20),
            job("wait-none", "blocked"),
            job("wait-old", "blocked", 10),
            job("done-old", "done", 1),
            job("done-new", "failed", 2),
            job("done-none", "done"),
        )
        assertEquals(
            mapOf(
                SessionSection.NeedsYou to listOf("wait-old", "wait-new", "wait-none"),
                SessionSection.Recent to listOf("done-new", "done-old", "done-none"),
            ),
            ids(rows),
        )
    }

    @Test
    fun anEmptyListHasNoSections() = assertEquals(emptyList(), sessionBoard(emptyList()))

    @Test
    fun keysStayUniqueWhateverIdsTheHostSends() {
        val rows = listOf("a", "a", "1:a", "0:a", "row-6", "a").map { SessionRow(sessionId = it) } +
            listOf(SessionRow(), SessionRow(id = "a"))
        val keys = sessionBoard(rows).flatMap { it.cards }.map { it.key }
        assertEquals(rows.size, keys.toSet().size)
    }
}
