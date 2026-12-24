package com.vibeskoding.familiar.app.ui.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.vibeskoding.familiar.app.chat.R
import com.vibeskoding.familiar.app.presentation.chat.ChatRow
import com.vibeskoding.familiar.app.presentation.chat.Expansion
import com.vibeskoding.familiar.app.presentation.chat.StepKind
import com.vibeskoding.familiar.app.presentation.chat.StepOutcome
import com.vibeskoding.familiar.core.design.Argb
import com.vibeskoding.familiar.core.design.ControlTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.format.formatElapsed
import com.vibeskoding.familiar.core.format.formatTokens
import com.vibeskoding.familiar.core.transcript.AgentTally
import com.vibeskoding.familiar.ui.system.component.FamiliarIconImage
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.StatusMark
import com.vibeskoding.familiar.ui.system.component.StatusShape
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.render.DiffStatText
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** The headline gets this much more of the row than the name may take. */
private const val HEADLINE_SHARE = 2f

/** One line of the timeline that a tap on it opens and closes, with [content] before the mark that says so. */
@Composable
internal fun TimelineRow(
    key: String,
    expansion: Expansion,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .openable(key, expansion, onToggle)
            .heightIn(ControlTokens.hitTouch.toComposeDp()),
        horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s2.toComposeDp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        content()
        ExpansionMark(expansion)
    }
}

/** One line of the timeline: a mark, the name, what it did, what came of it, and a way to open it or its agent. */
@Composable
internal fun StepView(row: ChatRow.Step, actions: RowActions) {
    val agentId = row.agentId
    if (agentId == null) {
        TimelineRow(row.key, row.expansion, actions.onToggle) { StepFacts(row) }
    } else {
        val label = stringResource(R.string.chat_agent_open)
        val opens = Modifier.clickable(onClickLabel = label, role = Role.Button) { actions.onAgent(agentId) }
        TimelineRow(row.key, Expansion.Nothing, actions.onToggle, opens) {
            StepFacts(row)
            ExpansionMark(Expansion.Closed)
        }
    }
}

@Composable
private fun RowScope.StepFacts(row: ChatRow.Step) {
    val muted = FamiliarTheme.palette.surface.foregroundMuted
    val outcome = row.outcome?.let { outcomeName(it) }
    // A figure at the end of the row does not say how the call ended, so the mark does.
    val agent = row.agent?.let { tallyText(it) }.orEmpty()
    val hasFigure = row.stat != null || agent.isNotEmpty() || (row.outcome == StepOutcome.Done && row.lines != null)
    OutcomeMark(row.outcome, outcome.takeIf { hasFigure })
    // The computer chooses the name: a long one must not push what the tool did off the row.
    val name = row.name.ifEmpty { kindName(row.kind) }
    FamiliarText(name, Modifier.weight(1f, fill = false), TextRole.Meta, muted, maxLines = 1)
    FamiliarText(row.headline, Modifier.weight(HEADLINE_SHARE), TextRole.Code, maxLines = 1)
    val stat = row.stat
    val lines = row.lines
    when {
        stat != null -> DiffStatText(stat)

        agent.isNotEmpty() -> FamiliarText(agent, role = TextRole.Meta, colour = muted, maxLines = 1)

        hasFigure && lines != null ->
            FamiliarText(
                text = pluralStringResource(R.plurals.chat_result_lines, lines, lines),
                role = TextRole.Meta,
                colour = muted,
                maxLines = 1,
            )

        outcome != null -> FamiliarText(outcome, role = TextRole.Meta, colour = muted, maxLines = 1)
    }
}

@Composable
private fun tallyText(agent: AgentTally): String = listOfNotNull(
    agent.tools?.let { pluralStringResource(R.plurals.chat_agent_tools, it.toInt(), it) },
    agent.millis?.let { formatElapsed(it) },
    agent.tokens?.let { stringResource(R.string.chat_working_tokens, formatTokens(it)) },
).joinToString(SEPARATOR)

/** Shows what became of a call; [name] says it where no word beside the mark does. */
@Composable
internal fun OutcomeMark(outcome: StepOutcome?, name: String?) {
    val shape = if (outcome == StepOutcome.Running) StatusShape.TurningArc else StatusShape.Disc
    val named = if (name == null) Modifier else Modifier.semantics { contentDescription = name }
    StatusMark(shape, markColour(outcome), named)
}

/** Says that a rewind took messages out of the conversation, and opens them. */
@Composable
internal fun RewoundView(row: ChatRow.Rewound, onToggle: (String) -> Unit) {
    TimelineRow(row.key, row.expansion, onToggle) {
        StatusMark(StatusShape.Disc, FamiliarTheme.palette.state.rewound)
        val text = pluralStringResource(R.plurals.chat_rewound, row.messages, row.messages)
        FamiliarText(text, Modifier.weight(1f), TextRole.Meta, FamiliarTheme.palette.surface.foregroundMuted)
    }
}

@Composable
internal fun ExpansionMark(expansion: Expansion) {
    val muted = FamiliarTheme.palette.surface.foregroundMuted
    when (expansion) {
        Expansion.Nothing -> Unit
        Expansion.Closed -> FamiliarIconImage(FamiliarIcon.ChevronRight, label = null, colour = muted)
        Expansion.Open -> FamiliarIconImage(FamiliarIcon.KeyboardArrowDown, label = null, colour = muted)
    }
}

@Composable
internal fun Modifier.openable(key: String, expansion: Expansion, onToggle: (String) -> Unit): Modifier {
    val (action, state) = when (expansion) {
        Expansion.Nothing -> return this
        Expansion.Closed -> R.string.chat_open_step to R.string.chat_closed
        Expansion.Open -> R.string.chat_close_step to R.string.chat_opened
    }
    val stateText = stringResource(state)
    return clickable(onClickLabel = stringResource(action), role = Role.Button) { onToggle(key) }
        .semantics { stateDescription = stateText }
}

@Composable
private fun markColour(outcome: StepOutcome?): Argb = when (outcome) {
    StepOutcome.Done -> FamiliarTheme.palette.accent.success

    StepOutcome.Failed -> FamiliarTheme.palette.accent.danger

    StepOutcome.Running -> FamiliarTheme.palette.state.working

    StepOutcome.WaitingForPermission, StepOutcome.MayWaitForPermission, StepOutcome.WaitingForAnswer ->
        FamiliarTheme.palette.state.waiting

    StepOutcome.NoResult, null -> FamiliarTheme.palette.state.saved
}

@Composable
private fun kindName(kind: StepKind): String = stringResource(
    when (kind) {
        StepKind.Tool -> R.string.chat_step_tool
        StepKind.Thinking -> R.string.chat_step_thinking
        StepKind.Summary -> R.string.chat_step_summary
        StepKind.Task -> R.string.chat_step_task
        StepKind.Command -> R.string.chat_step_command
        StepKind.CommandOutput -> R.string.chat_step_command_output
        StepKind.ShellInput -> R.string.chat_step_shell_input
        StepKind.ShellOutput -> R.string.chat_step_shell_output
        StepKind.SystemNote -> R.string.chat_step_system_note
    },
)

@Composable
private fun outcomeName(outcome: StepOutcome): String = stringResource(
    when (outcome) {
        StepOutcome.Done -> R.string.chat_outcome_done
        StepOutcome.Failed -> R.string.chat_outcome_failed
        StepOutcome.Running -> R.string.chat_outcome_running
        StepOutcome.WaitingForPermission -> R.string.chat_outcome_waiting_permission
        StepOutcome.MayWaitForPermission -> R.string.chat_outcome_may_wait_permission
        StepOutcome.WaitingForAnswer -> R.string.chat_outcome_waiting_answer
        StepOutcome.NoResult -> R.string.chat_outcome_no_result
    },
)
