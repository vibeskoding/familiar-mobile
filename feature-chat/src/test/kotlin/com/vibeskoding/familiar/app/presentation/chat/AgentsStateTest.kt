package com.vibeskoding.familiar.app.presentation.chat

import com.vibeskoding.familiar.core.transcript.AgentAction
import com.vibeskoding.familiar.core.transcript.AgentCount
import com.vibeskoding.familiar.core.transcript.AgentFacts
import com.vibeskoding.familiar.core.transcript.AgentId
import com.vibeskoding.familiar.core.transcript.AgentRun
import com.vibeskoding.familiar.core.transcript.AgentState
import com.vibeskoding.familiar.core.transcript.ToolKind
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.transcript.AgentsNow
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class AgentsStateTest {
    private fun run(id: String, state: AgentState = AgentState.Done, depth: Int = 0, startedAt: Long = 0L) = AgentRun(
        AgentFacts(checkNotNull(AgentId.parse(id)), startedAtMillis = startedAt),
        state,
        depth,
        tools = 0L,
        tokens = null,
        millis = null,
    )

    private fun content(vararg runs: AgentRun) =
        assertIs<AgentsState.Content>(agentsStateOf(AgentsNow.Known(runs.toList(), aheadMillis = 0L)))

    private fun List<AgentLine>.ids() = map { it.id.value }

    private fun finished(count: Int) = Array(count) { run("d$it", startedAt = 1_000L - it) }

    @Test
    fun tenAgentsThatAreOverShowAndTheEleventhIsFolded() {
        assertEquals(emptyList(), content().all)
        assertEquals(10, content(*finished(10)).first.size)
        val eleven = content(run("now", AgentState.Running), *finished(11))
        assertEquals(12, eleven.all.size)
        assertEquals(listOf("now") + List(10) { "d$it" }, eleven.first.ids())
        assertEquals(AgentCount(total = 12, running = 1), eleven.count)
    }

    @Test
    fun anOldAgentStaysWhileOneItStartedStays() {
        val old = arrayOf(
            run("old", startedAt = 1L),
            run("sister", depth = 1, startedAt = 1L),
            run("middle", depth = 1, startedAt = 1L),
            run("deep", AgentState.Running, depth = 2),
        )
        assertEquals(List(10) { "d$it" } + listOf("old", "middle", "deep"), content(*finished(10), *old).first.ids())
    }

    @Test
    fun aLineIsSafeToShowAndItsTimeIsThePhones() {
        val facts = AgentFacts(
            id = checkNotNull(AgentId.parse("a")),
            type = "Explore",
            task = "  Find\u202e it\nand more",
            startedAtMillis = 5_000L,
            last = AgentAction(ToolKind.Run, "ls\nrm"),
            model = "Opus 5.5",
        )
        val now = AgentsNow.Known(
            listOf(AgentRun(facts, AgentState.Running, 0, 2L, 3L, millis = null)),
            aheadMillis = 1_000L,
            problem = HostError.NotConnected,
        )
        val state = assertIs<AgentsState.Content>(agentsStateOf(now))
        val line = state.all.single()
        assertEquals(headlineOf("Find\u202e it\nand more") to "Explore", line.title to line.type)
        assertEquals(false, '\u202e' in line.title)
        assertEquals(AgentDoing(ToolKind.Run, "ls …"), line.doing)
        assertEquals(4_000L, line.startedAtMillis)
        assertEquals(ChatProblem.NotConnected, state.problem)
        val untitled = content(run("b")).all.single()
        assertEquals("" to null, untitled.title to untitled.doing)
    }

    @Test
    fun whatIsNotKnownIsSaid() {
        assertEquals(AgentsState.Loading, agentsStateOf(AgentsNow.Loading))
        assertEquals(AgentsState.Failed(ChatProblem.TooSlow), agentsStateOf(AgentsNow.Failed(HostError.TimedOut)))
    }
}
