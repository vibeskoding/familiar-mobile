package com.vibeskoding.familiar.app.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import com.vibeskoding.familiar.app.chat.R
import com.vibeskoding.familiar.app.presentation.chat.ChatRow
import com.vibeskoding.familiar.core.design.ControlTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.transcript.ToolKind
import com.vibeskoding.familiar.core.transcript.ToolTally
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.StatusMark
import com.vibeskoding.familiar.ui.system.component.StatusShape
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** One line for several tool calls: what they did, and how many failed or have no result yet. */
@Composable
internal fun GroupView(row: ChatRow.Group, onToggle: (String) -> Unit) {
    val palette = FamiliarTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .openable(row.key, row.expansion, onToggle)
            .heightIn(ControlTokens.hitTouch.toComposeDp()),
        horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s2.toComposeDp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val colour = when {
            row.open > 0 -> palette.state.saved
            row.failed > 0 -> palette.accent.danger
            else -> palette.accent.success
        }
        StatusMark(StatusShape.Disc, colour)
        FamiliarText(summaryOf(row), Modifier.weight(1f), TextRole.Meta)
        ExpansionMark(row.expansion)
    }
}

@Composable
internal fun ShowAllView(row: ChatRow.ShowAll, onToggle: (String) -> Unit) {
    Box(Modifier.padding(start = SpacingTokens.s6.toComposeDp())) {
        FamiliarButton(pluralStringResource(R.plurals.chat_show_all, row.lines, row.lines), { onToggle(row.key) })
    }
}

@Composable
private fun summaryOf(row: ChatRow.Group): String {
    val parts = row.tally.map { partOf(it) }.toMutableList()
    if (row.failed > 0) parts += pluralStringResource(R.plurals.chat_group_failed, row.failed, row.failed)
    if (row.open > 0) parts += pluralStringResource(R.plurals.chat_group_open, row.open, row.open)
    return parts.joinToString(" \u00b7 ")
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
