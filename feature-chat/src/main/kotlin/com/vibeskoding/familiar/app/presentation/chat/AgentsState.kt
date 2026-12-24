package com.vibeskoding.familiar.app.presentation.chat

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.core.transcript.AgentCount
import com.vibeskoding.familiar.core.transcript.AgentId
import com.vibeskoding.familiar.core.transcript.AgentRun
import com.vibeskoding.familiar.core.transcript.AgentState
import com.vibeskoding.familiar.core.transcript.ToolKind
import com.vibeskoding.familiar.core.transcript.agentCount
import com.vibeskoding.familiar.host.transcript.AgentsNow

/** So many agents that are over show at once; older ones are folded into one row (US-024.5). */
private const val SHOWN_OVER = 10

/**
 * One agent in the panel, [depth] agents below the main one; [title] and [doing] are safe to show. While it runs its
 * time counts from [startedAtMillis] on the phone's clock, else it took [millis]. What is not known is `null`.
 */
@Immutable
data class AgentLine(
    val id: AgentId,
    val state: AgentState,
    val depth: Int,
    val title: String,
    val type: String,
    val model: String?,
    val doing: AgentDoing?,
    val startedAtMillis: Long?,
    val millis: Long?,
    val tokens: Long?,
    val tools: Long,
)

/** What an agent did last: a call of [kind] on [text], or it wrote [text] when that is `null`. */
@Immutable
data class AgentDoing(val kind: ToolKind?, val text: String)

/** What the agents panel shows. */
@Immutable
sealed interface AgentsState {
    data object Loading : AgentsState

    data class Failed(val problem: ChatProblem) : AgentsState

    /** The agents in [all], of which [first] show before the person asks for the rest. */
    data class Content(
        val all: List<AgentLine>,
        val first: List<AgentLine>,
        val count: AgentCount,
        val problem: ChatProblem? = null,
    ) : AgentsState
}

/** O(n log n) for n agents. */
internal fun agentsStateOf(now: AgentsNow): AgentsState = when (now) {
    AgentsNow.Loading -> AgentsState.Loading

    is AgentsNow.Failed -> AgentsState.Failed(problemOf(now.error))

    is AgentsNow.Known -> {
        val all = now.runs.map { agentLineOf(it, now.aheadMillis) }
        AgentsState.Content(all, withoutOldest(all), agentCount(now.runs), now.problem?.let(::problemOf))
    }
}

internal fun agentLineOf(run: AgentRun, aheadMillis: Long): AgentLine {
    val facts = run.facts
    return AgentLine(
        id = facts.id,
        state = run.state,
        depth = run.depth,
        title = headlineOf(facts.task ?: facts.type.orEmpty()),
        type = headlineOf(facts.type.orEmpty()),
        model = facts.model?.let(::headlineOf),
        doing = facts.last?.let { AgentDoing(it.kind, headlineOf(it.text)) },
        startedAtMillis = facts.startedAtMillis?.let { it - aheadMillis },
        millis = run.millis,
        tokens = run.tokens,
        tools = run.tools,
    )
}

/**
 * [all] with the newest [SHOWN_OVER] of the agents that are over. An older one stays when one below it stays: else that
 * one would seem to stand under another agent. O(n log n).
 */
private fun withoutOldest(all: List<AgentLine>): List<AgentLine> {
    val newest = all.filter { it.state != AgentState.Running }.sortedByDescending { it.startedAtMillis ?: 0L }
        .take(SHOWN_OVER).map { it.id }.toSet()
    val kept = mutableListOf<AgentLine>()
    // The depth whose next agent upwards is the one that started the agents kept last.
    var wanted = -1
    for (line in all.asReversed()) {
        if (line.state == AgentState.Running || line.id in newest || line.depth == wanted) {
            kept += line
            wanted = line.depth - 1
        }
    }
    return kept.asReversed()
}
