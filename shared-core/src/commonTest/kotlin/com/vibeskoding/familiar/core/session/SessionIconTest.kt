package com.vibeskoding.familiar.core.session

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SessionIconTest {
    private fun job(state: String? = null, pid: Long? = null, status: String? = null) =
        SessionRow(sessionId = "s", kind = SessionRow.KIND_BACKGROUND, state = state, pid = pid, status = status)

    private fun live(status: String? = null, endState: String? = null, waitingFor: String? = null) = SessionRow(
        sessionId = "s",
        kind = "interactive",
        pid = 7,
        status = status,
        endState = endState,
        waitingFor = waitingFor,
    )

    private fun saved(endState: String?) = SessionRow(sessionId = "s", endState = endState)

    @Test
    fun theStatusOfEveryKindOfRow() {
        val cases = listOf(
            job("working") to SessionStatus.Working,
            job(status = "busy") to SessionStatus.Working,
            job("blocked") to SessionStatus.NeedsYou,
            job("done") to SessionStatus.Done,
            job("failed") to SessionStatus.Stopped,
            job("stopped") to SessionStatus.Stopped,
            job("new-thing", pid = 7) to SessionStatus.Idle,
            job("new-thing") to SessionStatus.Stopped,
            live("busy") to SessionStatus.Working,
            live("waiting") to SessionStatus.NeedsYou,
            live(waitingFor = "dialog") to SessionStatus.NeedsYou,
            live("idle") to SessionStatus.Idle,
            live("idle", endState = "done") to SessionStatus.Done,
            saved("done") to SessionStatus.Done,
            saved("failed") to SessionStatus.Stopped,
            saved("waiting") to SessionStatus.NeedsYou,
            saved("interrupted") to SessionStatus.Idle,
            saved(null) to SessionStatus.Idle,
            saved("done").copy(rewoundTo = "t") to SessionStatus.Archived,
        )
        cases.forEach { (row, status) -> assertEquals(status, statusOf(row), row.toString()) }
    }

    @Test
    fun anUnfinishedTurnOfALiveProcessIsStoppedOnlyOnceItIsIdle() {
        assertEquals(SessionStatus.Idle, statusOf(live(endState = "failed")))
        assertEquals(SessionStatus.Stopped, statusOf(live("idle", endState = "failed")))
    }

    @Test
    fun anOpenPanelShowsWhatItsProcessDoes() {
        assertEquals(SessionStatus.Working, statusOf(live("busy").copy(inOtherWindow = true)))
        assertEquals(SessionStatus.NeedsYou, statusOf(live("waiting").copy(inPanel = true)))
    }

    @Test
    fun anArchivedSessionIsGreyButStillWaits() {
        assertEquals(SessionStatus.Archived, statusOf(job("blocked"), ArchiveMark.Archived))
        assertTrue(needsPerson(job("blocked")))
        assertFalse(needsPerson(job("working")))
    }

    @Test
    fun aFolderIsInsideOnlyBelowTheProject() {
        val cases = listOf(
            Triple("/w", "/w", SessionPlace.Project),
            Triple("/w/", "/w", SessionPlace.Project),
            Triple("/w/a", "/w/", SessionPlace.Inside),
            Triple("/w-old", "/w", SessionPlace.Outside),
            Triple("/", "/w", SessionPlace.Outside),
            Triple("/w", "/", SessionPlace.Inside),
            Triple("/", "/", SessionPlace.Project),
            Triple("/W", "/w", SessionPlace.Outside),
            Triple("/é/😀", "/é", SessionPlace.Inside),
            Triple(null, "/w", SessionPlace.Outside),
            Triple("/w", null, SessionPlace.Outside),
            Triple("", "", SessionPlace.Outside),
        )
        cases.forEach { (folder, project, place) ->
            assertEquals(place, placeOf(folder, project), "$folder in $project")
        }
    }

    @Test
    fun onlyAnotherConversationMakesAFork() {
        val row = SessionRow(sessionId = "s", cwd = "/w")
        assertTrue(iconOf(row.copy(forkedFrom = "t"), "/w").forked)
        listOf(null, "", "s", "../t").forEach { assertFalse(iconOf(row.copy(forkedFrom = it), "/w").forked, "$it") }
        assertFalse(iconOf(row.copy(rewoundTo = "t", continued = true), "/w").forked)
    }

    @Test
    fun everyCellOfTheMatrixIsReachable() {
        val rows = listOf(
            saved(null),
            job("working"),
            job("blocked"),
            job("done"),
            job("failed"),
            saved(null).copy(rewoundTo = "t"),
        )
        val cells = rows.flatMap { row ->
            listOf("/w", "/w/a", "/x").flatMap { cwd ->
                listOf(null, "t").map { iconOf(row.copy(cwd = cwd, forkedFrom = it), "/w") }
            }
        }
        val cellCount = SessionStatus.entries.size * SessionPlace.entries.size * 2
        assertEquals(cellCount, cells.toSet().size)
    }
}
