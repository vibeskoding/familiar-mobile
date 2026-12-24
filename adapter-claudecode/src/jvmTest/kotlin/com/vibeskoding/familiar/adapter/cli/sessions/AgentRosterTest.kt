package com.vibeskoding.familiar.adapter.cli.sessions

import com.vibeskoding.familiar.core.session.SessionRow
import kotlin.test.Test
import kotlin.test.assertEquals

private const val TAB = "\t"
private const val NOW_SECONDS = 1_766_620_800L
private const val BUSY = "0f7a2c1e-1111-4222-8333-444455556666"
private const val OTHER = "9a1b2c3d-1111-4222-8333-444455556666"

class AgentRosterTest {
    private val roster = AgentRoster()

    private fun fact(session: String, agent: String, last: String, end: String = ""): String {
        val path = "./-w-app/$session/subagents/agent-$agent.jsonl"
        val fields = listOf("G", "7", "100", "0", "100", path, "", last, last, "1", "10", "", end, "Bash", "", "", "go")
        return fields.joinToString(TAB)
    }

    private fun running(vararg lines: String, pid: Long? = 7L): Int {
        lines.forEach(roster::take)
        roster.take(listOf("R", NOW_SECONDS.toString()).joinToString(TAB))
        return roster.counted(listOf(SessionRow(sessionId = BUSY, pid = pid))).single().runningAgents
    }

    @Test
    fun countsTheAgentsThatWroteLately() {
        assertEquals(2, running(fact(BUSY, "a1", "2025-12-25T00:00:00Z"), fact(BUSY, "a2", "2025-12-24T23:59:00Z")))
    }

    @Test
    fun doesNotCountOneThatEndedOrFellQuietOrBelongsToAnotherSession() {
        val count = running(
            fact(BUSY, "done", "2025-12-25T00:00:00Z", end = "done"),
            fact(BUSY, "quiet", "2025-12-24T23:50:00Z"),
            fact(OTHER, "theirs", "2025-12-25T00:00:00Z"),
        )

        assertEquals(0, count)
    }

    @Test
    fun countsTwoMinutesOfQuietAndNotOneSecondMore() {
        assertEquals(1, running(fact(BUSY, "edge", "2025-12-24T23:58:00Z"), fact(BUSY, "past", "2025-12-24T23:57:59Z")))
    }

    @Test
    fun countsNoneForASessionWithoutAProcess() {
        assertEquals(0, running(fact(BUSY, "a1", "2025-12-25T00:00:00Z"), pid = null))
    }

    @Test
    fun passesOverAFactOfNoSessionAndOneThatIsCutOff() {
        val noSession = listOf("G", "7", "100", "0", "100", "agent-x.jsonl").joinToString(TAB)

        assertEquals(0, running(noSession, listOf("G", "7").joinToString(TAB)))
    }
}
