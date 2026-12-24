package com.vibeskoding.familiar.core.transcript

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/** An agent that nothing else proves to run and that wrote nothing for this long shows no sign of life. */
public val AGENT_QUIET: Duration = 2.minutes

/** The same for an agent that is known to work beside the conversation: one long command writes nothing meanwhile. */
public val AGENT_LONG_QUIET: Duration = 10.minutes

/** What became of an agent, in the order a list shows them; without proof it is [NoResult], never [Running]. */
public enum class AgentState { Running, Failed, Stopped, NoResult, Done }

/**
 * One agent of a session as a list shows it, [depth] agents below the main one. [tools], [tokens] and [millis] are what
 * it used; while it runs, [millis] is `null` and its time counts from [AgentFacts.startedAtMillis].
 */
public data class AgentRun(
    val facts: AgentFacts,
    val state: AgentState,
    val depth: Int,
    val tools: Long,
    val tokens: Long?,
    val millis: Long?,
)

/**
 * What is known about the agents beside their own files: the [results] of the conversation's calls, the calls that are
 * [open] in the turn that goes on, whether the session [isAlive], and the computer's time.
 */
public data class AgentSurroundings(
    val results: Map<String, ToolResult>,
    val open: Set<String>,
    val isAlive: Boolean,
    val nowMillis: Long,
)

/**
 * The [agents] of a session as a tree in display order: under each agent the ones it started, the running first and
 * then the newest. An agent whose starter is not known stands under the main one, and so do agents that a damaged file
 * lets start each other. O(n log n) for n agents, each a node once.
 */
public fun agentRuns(agents: List<AgentFacts>, around: AgentSurroundings): List<AgentRun> {
    val starters = agents.flatMap { agent -> agent.calls.map { it to agent.id } }.toMap()
    val children = agents.groupBy { agent -> starters[agent.callId]?.takeIf { it != agent.id } }
    val runs = mutableListOf<AgentRun>()
    val seen = mutableSetOf<AgentId>()

    fun walk(start: List<AgentRun>) {
        val left = ArrayDeque(start)
        while (left.isNotEmpty()) {
            val run = left.removeFirst()
            if (!seen.add(run.facts.id)) continue
            runs += run
            val below = children[run.facts.id].orEmpty()
                .map { around.runOf(it, isStarterRunning = run.state == AgentState.Running, run.depth + 1) }
            below.sortedWith(FIRST_SHOWN).asReversed().forEach(left::addFirst)
        }
    }

    fun top(facts: List<AgentFacts>) =
        facts.map { around.runOf(it, isStarterRunning = false, depth = 0) }.sortedWith(FIRST_SHOWN)
    walk(top(children[null].orEmpty()))
    walk(top(agents.filter { it.id !in seen }))
    return runs
}

private val FIRST_SHOWN = compareBy<AgentRun> { it.state }.thenByDescending { it.facts.startedAtMillis ?: 0L }

private fun AgentSurroundings.runOf(agent: AgentFacts, isStarterRunning: Boolean, depth: Int): AgentRun {
    val state = stateOf(agent, isStarterRunning)
    // What the result of the call says is final; until then the agent's own file counts.
    val used = results[agent.callId]?.agent
    val started = agent.startedAtMillis
    val last = agent.lastAtMillis
    val lasted = if (started == null || last == null) null else (last - started).coerceAtLeast(0L)
    return AgentRun(
        facts = agent,
        state = state,
        depth = depth,
        tools = used?.tools ?: agent.tools,
        tokens = used?.tokens ?: agent.tokens,
        millis = if (state == AgentState.Running) null else used?.millis ?: lasted,
    )
}

private fun AgentSurroundings.stateOf(agent: AgentFacts, isStarterRunning: Boolean): AgentState {
    val result = results[agent.callId]
    val isBeside = result?.isLaunch == true
    val quiet = agent.lastAtMillis?.let { nowMillis - it } ?: Long.MAX_VALUE
    val patience = if (isBeside || isStarterRunning) AGENT_LONG_QUIET else AGENT_QUIET
    return when {
        result != null && result.failed -> AgentState.Failed
        result != null && !isBeside -> AgentState.Done
        agent.end != null -> agent.end.asState()
        !isAlive -> AgentState.NoResult
        agent.callId in open || quiet <= patience.inWholeMilliseconds -> AgentState.Running
        else -> AgentState.NoResult
    }
}

private fun AgentEnd.asState(): AgentState = when (this) {
    AgentEnd.Done -> AgentState.Done
    AgentEnd.Failed -> AgentState.Failed
    AgentEnd.Stopped -> AgentState.Stopped
}

/** How many agents a session ever started, the main one not counted, and how many of them run now. */
public data class AgentCount(val total: Int, val running: Int)

/** How many [runs] there are. O(n). */
public fun agentCount(runs: List<AgentRun>): AgentCount =
    AgentCount(runs.size, runs.count { it.state == AgentState.Running })
