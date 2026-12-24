package com.vibeskoding.familiar.app.presentation.chat

import com.vibeskoding.familiar.core.render.DiffHunk
import com.vibeskoding.familiar.core.render.diffStat
import com.vibeskoding.familiar.core.render.toHunk
import com.vibeskoding.familiar.core.transcript.ToolKind
import com.vibeskoding.familiar.core.transcript.ToolStep
import com.vibeskoding.familiar.core.transcript.toolKindOf

/** The fields that say most about a call, best first; without one of them the first field is used. */
private val TELLING_FIELDS =
    listOf("command", "file_path", "notebook_path", "path", "pattern", "query", "url", "description", "prompt")

private const val AGENT_TYPE = "subagent_type"

/** The rows of the call [step]: one line and, when it is open, everything it was asked and gave back. */
internal fun toolRows(key: String, step: ToolStep, facts: CallFacts, open: Set<String>): List<ChatRow> {
    val result = facts.results[step.id]
    val outcome = facts.outcomeOf(step)
    val isAgent = toolKindOf(step.name) == ToolKind.Agent
    val change = result?.patch.orEmpty().ifEmpty { step.edits.map { it.toHunk() } }
    val telling = TELLING_FIELDS.firstNotNullOfOrNull { name -> step.input.find { it.name == name } }
        ?: step.input.firstOrNull()
    val expansion = expansionOf(key, step.input.isEmpty() && result == null, open)
    val row = ChatRow.Step(
        key = key,
        kind = StepKind.Tool,
        name = headlineOf(if (isAgent) agentNameOf(step) else step.name),
        headline = headlineOf(telling?.value.orEmpty()),
        outcome = outcome,
        expansion = expansion,
        lines = result?.let { lineCount(it.text) }?.takeIf { it > 0 },
        stat = if (isProven(step, outcome, result?.patch.orEmpty())) diffStat(change) else null,
        agent = if (isAgent) facts.tallyOf(step) else null,
        agentId = if (isAgent) facts.agents[step.id]?.facts?.id else null,
    )
    if (expansion != Expansion.Open) return listOf(row)
    val details = DetailRows(open)
    val fields = step.input.withIndex().filterNot { it.value.name in step.editFields }.flatMap { (index, field) ->
        details.ofText("$key/in$index", DetailHeading.Field, headlineOf(field.name), field.value)
    }
    return listOf(row) + fields + details.ofChange("$key/diff", change) +
        result?.let { details.ofResult("$key/out", it) }.orEmpty()
}

/** An agent goes by what it is. No other tool may: its input would choose the name the person judges it by. */
private fun agentNameOf(step: ToolStep): String =
    step.input.find { it.name == AGENT_TYPE }?.value.orEmpty().ifBlank { step.name }

/** Whether the size of a change is known: the computer said it, or a new file is all of it. */
private fun isProven(step: ToolStep, outcome: StepOutcome, patch: List<DiffHunk>): Boolean =
    outcome == StepOutcome.Done &&
        (patch.isNotEmpty() || (step.edits.isNotEmpty() && toolKindOf(step.name) == ToolKind.Create))

internal fun expansionOf(key: String, isEmpty: Boolean, open: Set<String>): Expansion = when {
    isEmpty -> Expansion.Nothing
    key in open -> Expansion.Open
    else -> Expansion.Closed
}
