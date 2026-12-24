package com.vibeskoding.familiar.app.presentation.chat

import com.vibeskoding.familiar.core.session.TurnState
import com.vibeskoding.familiar.core.transcript.AgentRun
import com.vibeskoding.familiar.core.transcript.AgentState
import com.vibeskoding.familiar.core.transcript.AgentTally
import com.vibeskoding.familiar.core.transcript.ToolKind
import com.vibeskoding.familiar.core.transcript.ToolResult
import com.vibeskoding.familiar.core.transcript.ToolStep
import com.vibeskoding.familiar.core.transcript.toolKindOf

/** Tools that ask the person something: a question, or whether a plan is good. */
private val ASKING_TOOLS = setOf("AskUserQuestion", "ExitPlanMode")

/**
 * What is known about tool calls: their [results] by the id of the call, the calls of the running turn that are still
 * [open], what the session does now ([turn]) and the [agents] by the call that started them. [askers] are the open
 * calls that can ask for permission; an agent's call never does.
 */
internal data class CallFacts(
    val results: Map<String, ToolResult> = emptyMap(),
    val open: Set<String> = emptySet(),
    val turn: TurnState = TurnState.Unknown,
    val agents: Map<String, AgentRun> = emptyMap(),
    val askers: Set<String> = open,
) {
    private val unanswered: Int by lazy { askers.count { it !in results } }

    /**
     * What became of [step]. While the session waits for the person, no call without a result reads as running, and
     * with several of them none is said to be the one that waits (US-039.2, DEC-228). An agent works on by itself; what
     * waits then is a call of its own (DEC-193).
     */
    fun outcomeOf(step: ToolStep): StepOutcome {
        val result = results[step.id]
        return when {
            result != null && result.isLaunch -> agents[step.id]?.let(::outcomeOf) ?: StepOutcome.NoResult
            result != null -> if (result.failed) StepOutcome.Failed else StepOutcome.Done
            step.id !in open -> StepOutcome.NoResult
            turn == TurnState.Working -> StepOutcome.Running
            turn != TurnState.WaitingForPerson -> StepOutcome.NoResult
            step.name in ASKING_TOOLS -> StepOutcome.WaitingForAnswer
            toolKindOf(step.name) == ToolKind.Agent -> StepOutcome.Running
            unanswered > 1 -> StepOutcome.MayWaitForPermission
            else -> StepOutcome.WaitingForPermission
        }
    }

    /** What the agent of [step] used once it is over; `null` when that is not known. */
    fun tallyOf(step: ToolStep): AgentTally? {
        val run = agents[step.id]?.takeIf { it.state != AgentState.Running }
        return results[step.id]?.agent ?: run?.let { AgentTally(it.tools, it.tokens, it.millis) }
    }
}

private fun outcomeOf(run: AgentRun): StepOutcome = when (run.state) {
    AgentState.Running -> StepOutcome.Running
    AgentState.Done -> StepOutcome.Done
    AgentState.Failed -> StepOutcome.Failed
    AgentState.Stopped, AgentState.NoResult -> StepOutcome.NoResult
}
