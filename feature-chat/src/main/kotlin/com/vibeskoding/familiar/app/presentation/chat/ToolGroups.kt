package com.vibeskoding.familiar.app.presentation.chat

import com.vibeskoding.familiar.core.render.DiffStat
import com.vibeskoding.familiar.core.transcript.ToolKind
import com.vibeskoding.familiar.core.transcript.ToolStep
import com.vibeskoding.familiar.core.transcript.toolKindOf
import com.vibeskoding.familiar.core.transcript.toolTally

/** So many calls in a row collapse under one summary; fewer do not (US-022.1). */
private const val SMALLEST_GROUP = 3

/** The rows of one line; [calls] are its tool calls when it holds nothing else, else empty. */
internal class LineOfRows(val rows: List<ChatRow>, val calls: List<ToolStep>)

/**
 * [lines] by their offset with every run of [SMALLEST_GROUP] or more tool calls under one summary. A group with a call
 * that runs or waits starts open and any other starts closed; the person's tap turns that around. O(rows + calls).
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
        val key = "$first/group"
        val steps = run.flatMap { it.second.rows }.filterIsInstance<ChatRow.Step>()
        val group = groupOf(key, calls, steps, isTurned = key in open[first].orEmpty())
        for ((offset, line) in run) {
            val own = if (group.expansion == Expansion.Open) line.rows else emptyList()
            put(offset, listOfNotNull(group.takeIf { offset == first }) + own)
        }
    }
    run.clear()
}

/** The summary of [calls], whose rows are [steps] in the same order. */
private fun groupOf(key: String, calls: List<ToolStep>, steps: List<ChatRow.Step>, isTurned: Boolean): ChatRow.Group {
    val over = calls.zip(steps).filter { (_, step) -> step.outcome?.isOver == true }
    val now = nowOf(calls, steps)
    val isOpen = (now != GroupNow.Over) != isTurned
    return ChatRow.Group(
        key = key,
        calls = calls.size,
        tally = toolTally(over.map { it.first }),
        failed = steps.count { it.outcome == StepOutcome.Failed },
        open = steps.count { it.outcome == StepOutcome.NoResult },
        stat = steps.mapNotNull { it.stat }.reduceOrNull(DiffStat::plus),
        now = now,
        expansion = if (isOpen) Expansion.Open else Expansion.Closed,
    )
}

private fun nowOf(calls: List<ToolStep>, steps: List<ChatRow.Step>): GroupNow {
    val waiting = steps.count { it.outcome?.isWaiting == true }
    val running = calls.filterIndexed { index, _ -> steps[index].outcome == StepOutcome.Running }
        .map { toolKindOf(it.name) }
    return when {
        waiting > 0 -> GroupNow.Waiting(waiting)
        running.isNotEmpty() -> GroupNow.Running(running.last(), running.count { it == ToolKind.Agent })
        else -> GroupNow.Over
    }
}

private val StepOutcome.isWaiting: Boolean
    get() = this == StepOutcome.WaitingForPermission || this == StepOutcome.MayWaitForPermission ||
        this == StepOutcome.WaitingForAnswer

/** Whether nothing more comes from the call. */
private val StepOutcome.isOver: Boolean get() = this != StepOutcome.Running && !isWaiting
