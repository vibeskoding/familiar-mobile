package com.vibeskoding.familiar.core.transcript

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val MINUTE = 60_000L
private const val NOW = 100 * MINUTE

class AgentRunsTest {
    private fun agent(
        id: String,
        startedAt: Long = NOW - MINUTE,
        lastAt: Long = NOW,
        end: AgentEnd? = null,
        calls: Set<String> = emptySet(),
    ) = AgentFacts(
        id = checkNotNull(AgentId.parse(id)),
        callId = "call-$id",
        startedAtMillis = startedAt,
        lastAtMillis = lastAt,
        tools = 1L,
        tokens = 10L,
        end = end,
        calls = calls,
    )

    private fun around(
        results: Map<String, ToolResult> = emptyMap(),
        open: Set<String> = emptySet(),
        isAlive: Boolean = true,
    ) = AgentSurroundings(results, open, isAlive, NOW)

    private fun stateOf(agent: AgentFacts, around: AgentSurroundings = around()) =
        agentRuns(listOf(agent), around).single().state

    @Test
    fun anIdIsSafeInAPath() {
        assertEquals("a-1_B", AgentId.parse("a-1_B")?.value)
        for (raw in listOf("", "a/b", "..", "a b", "a'b", "x".repeat(129))) assertNull(AgentId.parse(raw), raw)
    }

    @Test
    fun theResultOfTheCallIsFinal() {
        val failed = around(mapOf("call-a" to ToolResult("no", failed = true)))
        assertEquals(AgentState.Failed, stateOf(agent("a", end = AgentEnd.Done), failed))
        assertEquals(AgentState.Done, stateOf(agent("a"), around(mapOf("call-a" to ToolResult("ok")))))
        assertEquals(AgentState.Running, stateOf(agent("a"), around(mapOf("call-b" to ToolResult("ok")))))
    }

    @Test
    fun anAgentBesideTheConversationRunsUntilItsOwnFileEnds() {
        val launched = around(mapOf("call-a" to ToolResult("started", isLaunch = true)))
        assertEquals(AgentState.Running, stateOf(agent("a", lastAt = NOW - 10 * MINUTE), launched))
        assertEquals(AgentState.NoResult, stateOf(agent("a", lastAt = NOW - 10 * MINUTE - 1), launched))
        assertEquals(AgentState.Done, stateOf(agent("a", end = AgentEnd.Done), launched))
        assertEquals(AgentState.Stopped, stateOf(agent("a", end = AgentEnd.Stopped), launched))
        assertEquals(AgentState.Failed, stateOf(agent("a", end = AgentEnd.Failed), launched))
    }

    @Test
    fun withoutASignOfLifeNothingRuns() {
        assertEquals(AgentState.Running, stateOf(agent("a", lastAt = NOW - 2 * MINUTE)))
        assertEquals(AgentState.NoResult, stateOf(agent("a", lastAt = NOW - 2 * MINUTE - 1)))
        assertEquals(AgentState.Running, stateOf(agent("a", lastAt = 0L), around(open = setOf("call-a"))))
        assertEquals(AgentState.NoResult, stateOf(agent("a"), around(open = setOf("call-a"), isAlive = false)))
        assertEquals(AgentState.NoResult, stateOf(agent("a").copy(lastAtMillis = null)))
    }

    @Test
    fun agentsStandUnderTheOneThatStartedThem() {
        val agents = listOf(
            agent("done", startedAt = NOW - 3 * MINUTE, end = AgentEnd.Done),
            agent("old", startedAt = NOW - 9 * MINUTE, calls = setOf("call-low", "call-lower")),
            agent("low", startedAt = NOW - 8 * MINUTE, lastAt = NOW - 9 * MINUTE),
            agent("lower", startedAt = NOW - 7 * MINUTE, calls = setOf("call-deep")),
            agent("deep"),
            agent("new", startedAt = NOW - 2 * MINUTE),
            agent("lost").copy(callId = null, end = AgentEnd.Failed),
        )
        val shown = agentRuns(agents, around()).map { it.facts.id.value to it.depth }
        // "low" was quiet for long, but the agent that started it works.
        val expected = listOf("new" to 0, "old" to 0, "lower" to 1, "deep" to 2, "low" to 1, "lost" to 0, "done" to 0)
        assertEquals(expected, shown)
        assertEquals(AgentState.Running, agentRuns(agents, around()).single { it.facts.id.value == "low" }.state)
    }

    @Test
    fun agentsThatStartEachOtherAreShownOnce() {
        val loop = listOf(
            agent("a", calls = setOf("call-b")),
            agent("b", calls = setOf("call-a")),
            agent("self", calls = setOf("call-self")),
        )
        assertEquals(setOf("a", "b", "self"), agentRuns(loop, around()).map { it.facts.id.value }.toSet())
        assertEquals(3, agentRuns(loop, around()).size)
        assertEquals(emptyList(), agentRuns(emptyList(), around()))
    }

    @Test
    fun whatAnAgentUsedIsTakenFromItsResultFirst() {
        val used = ToolResult("ok", agent = AgentTally(tools = 5L, tokens = null, millis = 7L))
        val told = agentRuns(listOf(agent("a")), around(mapOf("call-a" to used))).single()
        assertEquals(Triple(5L, 10L, 7L), Triple(told.tools, told.tokens, told.millis))
        val ended = agentRuns(listOf(agent("a", end = AgentEnd.Done)), around()).single()
        assertEquals(Triple(1L, 10L, MINUTE), Triple(ended.tools, ended.tokens, ended.millis))
        assertNull(agentRuns(listOf(agent("a")), around()).single().millis)
        assertEquals(0L, agentRuns(listOf(agent("a", lastAt = 0L, end = AgentEnd.Done)), around()).single().millis)
    }
}
