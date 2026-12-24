package com.vibeskoding.familiar.app.presentation.chat

import com.vibeskoding.familiar.core.transcript.ToolStep
import com.vibeskoding.familiar.core.transcript.toolTally

/** So many calls in a row collapse under one summary; fewer do not (US-022.1). */
private const val SMALLEST_GROUP = 3

/** The rows of one line; [calls] are its tool calls when it holds nothing else, else empty. */
internal class LineOfRows(val rows: List<ChatRow>, val calls: List<ToolStep>)

/**
 * [lines] by their offset with every run of [SMALLEST_GROUP] or more tool calls under one summary. A group with a call
 * that has no result starts open and any other starts closed; the person's tap turns that around. O(rows + calls).
 */
internal fun grouped(lines: Map<Long, LineOfRows>, open: OpenSteps): Map<Long, List<ChatRow>> {
    val result = LinkedHashMap<Long, List<ChatRow>>(lines.size)
    val run = mutableListOf<Pair<Long, LineOfRows>>()
    for ((offset, line) in lines) {
        when {
            line.calls.isNotEmpty() -> run += offset to line

            // A line that draws nothing, like a result, does not end the run.
            line.rows.isNotEmpty() -> {
                result.addRun(run, open)
                result[offset] = line.rows
            }
        }
    }
    result.addRun(run, open)
    return result
}

/** Moves [run] here, each line under its own offset; the summary belongs to the first. */
private fun MutableMap<Long, List<ChatRow>>.addRun(run: MutableList<Pair<Long, LineOfRows>>, open: OpenSteps) {
    val calls = run.flatMap { it.second.calls }
    if (calls.size < SMALLEST_GROUP) {
        run.forEach { (offset, line) -> put(offset, line.rows) }
    } else {
        val first = run.first().first
        val steps = run.flatMap { it.second.rows }.filterIsInstance<ChatRow.Step>()
        val unanswered = steps.count { it.outcome == StepOutcome.NoResult }
        val key = "$first/group"
        val isOpen = (unanswered > 0) != (key in open[first].orEmpty())
        val failed = steps.count { it.outcome == StepOutcome.Failed }
        val expansion = if (isOpen) Expansion.Open else Expansion.Closed
        val group = ChatRow.Group(key, toolTally(calls), calls.size, failed, unanswered, expansion)
        for ((offset, line) in run) {
            put(offset, listOfNotNull(group.takeIf { offset == first }) + if (isOpen) line.rows else emptyList())
        }
    }
    run.clear()
}
