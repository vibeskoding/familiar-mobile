package com.vibeskoding.familiar.adapter.cli.sessions

import com.vibeskoding.familiar.adapter.cli.agents.AgentLedger
import com.vibeskoding.familiar.adapter.cli.agents.FACTS_MARK
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.transcript.AgentSurroundings
import com.vibeskoding.familiar.core.transcript.agentCount
import com.vibeskoding.familiar.core.transcript.agentRuns
import com.vibeskoding.familiar.host.transcript.AgentsSeen

/** The field of a fact line that holds the path of the agent's file, its mark counted. */
private const val PATH_FIELD = 5

private const val AGENTS_FOLDER = "/subagents/"

/**
 * The agents of every session as the feed reports them, and how many of each run (US-017.1, DEC-78). It counts by the
 * rule of the chat, with the evidence the files alone give: an agent without it never counts as running.
 * Space O(agents).
 */
internal class AgentRoster {
    private val ledgers = mutableMapOf<String, AgentLedger>()
    private var seen: Map<String, AgentsSeen> = emptyMap()

    /** Takes one fact line or the line with the computer's time. O(line), or O(agents) for the time. */
    fun take(line: String) {
        val fields = line.split('\t')
        if (fields.first() == FACTS_MARK) {
            val path = fields.getOrNull(PATH_FIELD).orEmpty()
            val session = path.substringBeforeLast(AGENTS_FOLDER, "").substringAfterLast('/')
            if (session.isNotEmpty()) ledgers.getOrPut(session, ::AgentLedger).take(line)
        } else {
            seen = ledgers.mapNotNull { (session, ledger) -> ledger.take(line)?.let { session to it } }.toMap()
        }
    }

    /** [rows] with the number of agents that run in each; none runs without a process. O(rows + agents log agents). */
    fun counted(rows: List<SessionRow>): List<SessionRow> = rows.map { row ->
        val now = row.sessionId?.let(seen::get)
        if (now == null || !row.hasProcess) row else row.copy(runningAgents = running(now))
    }

    private fun running(now: AgentsSeen): Int {
        val around = AgentSurroundings(emptyMap(), emptySet(), isAlive = true, nowMillis = now.atMillis)
        return agentCount(agentRuns(now.agents, around)).running
    }
}
