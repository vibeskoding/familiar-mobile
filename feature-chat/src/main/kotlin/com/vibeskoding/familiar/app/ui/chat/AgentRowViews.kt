package com.vibeskoding.familiar.app.ui.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import com.vibeskoding.familiar.app.chat.R
import com.vibeskoding.familiar.app.presentation.chat.AgentLine
import com.vibeskoding.familiar.core.design.Argb
import com.vibeskoding.familiar.core.design.ControlTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.format.formatElapsed
import com.vibeskoding.familiar.core.format.formatTokens
import com.vibeskoding.familiar.core.transcript.AgentId
import com.vibeskoding.familiar.core.transcript.AgentState
import com.vibeskoding.familiar.ui.system.component.FamiliarIconImage
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.StatusMark
import com.vibeskoding.familiar.ui.system.component.StatusShape
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** A deeper agent is indented no further, so that its title still has room on a narrow screen. */
private const val DEEPEST_INDENT = 4

@Composable
internal fun MainRow(main: MainAgent, now: Long) {
    val working = main.working
    val elapsed = working?.startedAtMillis?.let { formatElapsed((now - it).coerceAtLeast(0L)) }
    PanelRow(depth = 0) {
        val colour = if (working == null) FamiliarTheme.palette.state.saved else FamiliarTheme.palette.state.working
        StatusMark(if (working == null) StatusShape.Disc else StatusShape.TurningArc, colour)
        FamiliarText(main.title, Modifier.weight(1f), maxLines = 1)
        val state = stringResource(if (working == null) R.string.chat_agents_main_idle else R.string.chat_working)
        Muted(listOfNotNull(state, elapsed).joinToString(SEPARATOR))
    }
}

/** One line: its state, its title and its time. What it does now, its tokens and its state are in its name. */
@Composable
internal fun AgentRowView(line: AgentLine, now: Long, onOpen: (AgentId) -> Unit) {
    val title = line.title.ifEmpty { stringResource(R.string.chat_agent_untitled) }
    val state = stringResource(nameOf(line.state))
    val doing = doingText(line)
    val time = timeOf(line, now)
    val name = listOfNotNull(title, state, doing, time, tokensText(line.tokens)).joinToString(SEPARATOR)
    val openLabel = stringResource(R.string.chat_agent_open)
    PanelRow(
        line.depth + 1,
        Modifier.clickable(onClickLabel = openLabel, role = Role.Button) { onOpen(line.id) }.clearAndSetSemantics {
            contentDescription = name
            role = Role.Button
            onClick(openLabel) {
                onOpen(line.id)
                true
            }
        },
    ) {
        AgentMark(line.state)
        FamiliarText(title, Modifier.weight(1f), maxLines = 1)
        doing?.let { FamiliarText(it, Modifier.weight(1f), TextRole.Meta, muted(), maxLines = 1) }
        Muted(time ?: state)
        FamiliarIconImage(FamiliarIcon.ChevronRight, label = null, colour = muted())
    }
}

@Composable
private fun PanelRow(depth: Int, modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val gap = SpacingTokens.s2.toComposeDp()
    val indent = SpacingTokens.s4.toComposeDp() * depth.coerceAtMost(DEEPEST_INDENT)
    Row(
        modifier.fillMaxWidth()
            .padding(start = SpacingTokens.padding.toComposeDp() + indent, end = SpacingTokens.padding.toComposeDp())
            .heightIn(ControlTokens.hitTouch.toComposeDp()),
        Arrangement.spacedBy(gap),
        Alignment.CenterVertically,
        content,
    )
}

@Composable
internal fun AgentMark(state: AgentState) =
    StatusMark(if (state == AgentState.Running) StatusShape.TurningArc else StatusShape.Disc, colourOf(state))

@Composable
private fun colourOf(state: AgentState): Argb = when (state) {
    AgentState.Running -> FamiliarTheme.palette.state.working
    AgentState.Failed -> FamiliarTheme.palette.accent.danger
    AgentState.Done -> FamiliarTheme.palette.accent.success
    AgentState.Stopped, AgentState.NoResult -> FamiliarTheme.palette.state.saved
}

internal fun nameOf(state: AgentState): Int = when (state) {
    AgentState.Running -> R.string.chat_outcome_running
    AgentState.Failed -> R.string.chat_outcome_failed
    AgentState.Stopped -> R.string.chat_agent_stopped
    AgentState.NoResult -> R.string.chat_outcome_no_result
    AgentState.Done -> R.string.chat_agent_finished
}

/** What a running agent does; one that is over does nothing. */
@Composable
private fun doingText(line: AgentLine): String? {
    val doing = line.doing?.takeIf { line.state == AgentState.Running }
    val kind = doing?.kind?.let { stringResource(presentOf(it)) }
    return listOfNotNull(kind, doing?.text?.ifEmpty { null }).joinToString(" ").ifEmpty { null }
}

internal fun timeOf(line: AgentLine, now: Long): String? {
    val started = line.startedAtMillis
    val running = if (started == null) null else (now - started).coerceAtLeast(0L)
    return (if (line.state == AgentState.Running) running else line.millis)?.let { formatElapsed(it) }
}

@Composable
internal fun tokensText(tokens: Long?): String? =
    tokens?.takeIf { it > 0L }?.let { stringResource(R.string.chat_working_tokens, formatTokens(it)) }

@Composable
private fun Muted(text: String) = FamiliarText(text, role = TextRole.Meta, colour = muted(), maxLines = 1)

@Composable
private fun muted(): Argb = FamiliarTheme.palette.surface.foregroundMuted
