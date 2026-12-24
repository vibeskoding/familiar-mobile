package com.vibeskoding.familiar.app.ui.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.chat.R
import com.vibeskoding.familiar.app.presentation.chat.ChatRow
import com.vibeskoding.familiar.app.presentation.chat.GroupNow
import com.vibeskoding.familiar.app.presentation.chat.StepOutcome
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.transcript.ToolKind
import com.vibeskoding.familiar.core.transcript.ToolTally
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.render.DiffStatText
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** Stands between the parts of a line. */
internal const val SEPARATOR = " \u00b7 "

/** One line for several tool calls: what they did or do, how many wait, failed or never ended, and what changed. */
@Composable
internal fun GroupView(row: ChatRow.Group, onToggle: (String) -> Unit) {
    TimelineRow(row.key, row.expansion, onToggle) {
        OutcomeMark(outcomeOf(row), name = null)
        val muted = FamiliarTheme.palette.surface.foregroundMuted
        when (val now = row.now) {
            GroupNow.Over -> Summary(finishedParts(row))

            is GroupNow.Running -> {
                FamiliarText(stringResource(presentOf(now.kind)), Modifier.weight(1f, fill = false), TextRole.Meta)
                FamiliarText(runningText(row.calls, now.agents), Modifier.weight(1f), TextRole.Meta, muted)
            }

            is GroupNow.Waiting -> Summary(waitingParts(row, now.calls))
        }
        row.stat?.let { DiffStatText(it) }
    }
}

@Composable
private fun RowScope.Summary(parts: List<String>) =
    FamiliarText(parts.joinToString(SEPARATOR), Modifier.weight(1f), TextRole.Meta)

private fun outcomeOf(row: ChatRow.Group): StepOutcome = when (row.now) {
    is GroupNow.Running -> StepOutcome.Running

    is GroupNow.Waiting -> StepOutcome.WaitingForPermission

    GroupNow.Over -> when {
        row.failed > 0 -> StepOutcome.Failed
        row.open > 0 -> StepOutcome.NoResult
        else -> StepOutcome.Done
    }
}

@Composable
private fun runningText(calls: Int, agents: Int): String = listOfNotNull(
    pluralStringResource(R.plurals.chat_group_calls, calls, calls),
    if (agents > 0) pluralStringResource(R.plurals.chat_group_running, agents, agents) else null,
).joinToString(SEPARATOR)

@Composable
private fun waitingParts(row: ChatRow.Group, calls: Int): List<String> = if (row.tally.isEmpty()) {
    listOf(pluralStringResource(R.plurals.chat_group_waiting_to_run, calls, calls))
} else {
    finishedParts(row) + pluralStringResource(R.plurals.chat_group_waiting, calls, calls)
}

@Composable
internal fun ShowAllView(row: ChatRow.ShowAll, onToggle: (String) -> Unit) {
    Box(Modifier.padding(start = SpacingTokens.s6.toComposeDp())) {
        FamiliarButton(pluralStringResource(R.plurals.chat_show_all, row.lines, row.lines), { onToggle(row.key) })
    }
}

@Composable
private fun finishedParts(row: ChatRow.Group): List<String> {
    val parts = row.tally.map { partOf(it) }.toMutableList()
    if (row.failed > 0) parts += pluralStringResource(R.plurals.chat_group_failed, row.failed, row.failed)
    if (row.open > 0) parts += pluralStringResource(R.plurals.chat_group_open, row.open, row.open)
    return parts
}

internal fun presentOf(kind: ToolKind): Int = when (kind) {
    ToolKind.Read -> R.string.chat_does_read
    ToolKind.Search -> R.string.chat_does_search
    ToolKind.Fetch -> R.string.chat_does_fetch
    ToolKind.Run -> R.string.chat_does_run
    ToolKind.Agent -> R.string.chat_does_agent
    ToolKind.Other -> R.string.chat_does_other
    ToolKind.Create -> R.string.chat_does_create
    ToolKind.Edit -> R.string.chat_does_edit
}

@Composable
private fun partOf(tally: ToolTally): String {
    val text = when (tally.kind) {
        ToolKind.Read -> R.plurals.chat_did_read
        ToolKind.Search -> R.plurals.chat_did_search
        ToolKind.Fetch -> R.plurals.chat_did_fetch
        ToolKind.Run -> R.plurals.chat_did_run
        ToolKind.Agent -> R.plurals.chat_did_agent
        ToolKind.Other -> R.plurals.chat_did_other
        ToolKind.Create -> R.plurals.chat_did_create
        ToolKind.Edit -> R.plurals.chat_did_edit
    }
    return pluralStringResource(text, tally.count, tally.count)
}
