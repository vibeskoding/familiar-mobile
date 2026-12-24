package com.vibeskoding.familiar.app.ui.sessions

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.vibeskoding.familiar.app.sessions.R
import com.vibeskoding.familiar.core.design.RowTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.organise.OverviewCard
import com.vibeskoding.familiar.core.organise.nameOf
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.session.SessionStatus
import com.vibeskoding.familiar.core.text.cleanName
import com.vibeskoding.familiar.ui.system.component.FamiliarIconImage
import com.vibeskoding.familiar.ui.system.component.FamiliarMenu
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp
import com.vibeskoding.familiar.ui.system.R as SystemR

/** One session. A tap opens it; a long press opens its menu (US-017.7, US-019.1). */
@Composable
internal fun SessionListRow(
    card: OverviewCard,
    context: RowContext,
    actions: SessionListActions,
    onDialog: (ListDialog) -> Unit,
    modifier: Modifier = Modifier,
) {
    var isMenuOpen by rememberSaveable { mutableStateOf(false) }
    var areDetailsOpen by rememberSaveable { mutableStateOf(false) }
    Box(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    role = Role.Button,
                    onLongClickLabel = stringResource(SystemR.string.system_more_actions),
                    onLongClick = { isMenuOpen = true },
                    onClick = { actions.onOpen(card.entry.ref) },
                )
                .heightIn(min = RowTokens.sessionTwoLineCompact.toComposeDp())
                .padding(SpacingTokens.edgeWide.toComposeDp(), SpacingTokens.rowPad.toComposeDp()),
            horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s3.toComposeDp()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusIcon(card.icon, stringResource(wordOf(card.activity)))
            RowText(card, context, Modifier.weight(1f))
        }
        if (isMenuOpen) {
            val targets = MenuTargets(actions, onDialog) { areDetailsOpen = true }
            FamiliarMenu(menuOf(card, context, targets)) { isMenuOpen = false }
        }
    }
    if (areDetailsOpen) SessionDetails(card, context.nowMillis) { areDetailsOpen = false }
}

/** The title with the small facts beside it, then the place, then what the session waits for. */
@Composable
private fun RowText(card: OverviewCard, context: RowContext, modifier: Modifier) {
    val row = card.entry.row
    val muted = FamiliarTheme.palette.surface.foregroundMuted
    Column(modifier) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s2.toComposeDp()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MarkedText(titleOf(row), context.search, Modifier.weight(1f), TextRole.Row, maxLines = 2)
            RowFacts(card, context)
        }
        val place = listOfNotNull(
            context.nameOf(card.entry.ref.computerId, row.cwd),
            card.entry.computerLabel.takeIf { context.showsComputer },
        ).joinToString(" · ")
        Row(horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s2.toComposeDp())) {
            MarkedText(place, context.search, Modifier.weight(1f), TextRole.Meta, muted, maxLines = 1)
            RunningAgents(row.runningAgents)
        }
        cleanName(row.waitingFor).takeIf { it.isNotEmpty() }?.let {
            FamiliarText(stringResource(SystemR.string.waiting_for, it), role = TextRole.Meta, maxLines = 2)
        }
    }
}

/** "2 agents" while agents of the session run; nothing else (US-017.1, DEC-78). */
@Composable
private fun RunningAgents(count: Int) {
    if (count <= 0) return
    val text = pluralStringResource(R.plurals.sessions_agents_running, count, count)
    val muted = FamiliarTheme.palette.surface.foregroundMuted
    FamiliarText(text, role = TextRole.Meta, colour = muted, maxLines = 1)
}

/** What the session does, whether it runs in the background, and how long ago it was active. */
@Composable
private fun RowFacts(card: OverviewCard, context: RowContext) {
    val palette = FamiliarTheme.palette
    val muted = palette.surface.foregroundMuted
    val row = card.entry.row
    val needsYou = card.icon.status == SessionStatus.NeedsYou
    val word = if (card.entry.ref in context.changing) R.string.sessions_organise_changing else wordOf(card.activity)
    val colour = if (needsYou) palette.state.waitingText else muted
    FamiliarText(stringResource(word), role = TextRole.Meta, colour = colour, maxLines = 1)
    if (row.kind == SessionRow.KIND_BACKGROUND) {
        FamiliarIconImage(FamiliarIcon.Layers, stringResource(SystemR.string.background_session), colour = muted)
    }
    row.lastActiveAt?.let { FamiliarText(ageText(it, context.nowMillis), role = TextRole.Meta, colour = muted) }
}

/** The name the person or the agent gave it, else its id; one clean line. */
@Composable
internal fun titleOf(row: SessionRow): String = nameOf(row).ifEmpty { stringResource(SystemR.string.untitled_session) }
