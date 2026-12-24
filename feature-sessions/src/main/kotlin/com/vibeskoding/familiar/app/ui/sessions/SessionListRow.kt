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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.vibeskoding.familiar.app.sessions.R
import com.vibeskoding.familiar.core.design.RowTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.session.OverviewCard
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.session.SessionStatus
import com.vibeskoding.familiar.core.text.cleanName
import com.vibeskoding.familiar.ui.system.component.FamiliarIconImage
import com.vibeskoding.familiar.ui.system.component.FamiliarMenu
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.MenuEntry
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.icons.UiAction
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
            FamiliarMenu(menuOf(card.entry, actions) { areDetailsOpen = true }) { isMenuOpen = false }
        }
    }
    if (areDetailsOpen) SessionDetails(card, context.nowMillis) { areDetailsOpen = false }
}

@Composable
private fun RowText(card: OverviewCard, context: RowContext, modifier: Modifier) {
    val row = card.entry.row
    val palette = FamiliarTheme.palette
    val muted = palette.surface.foregroundMuted
    Column(modifier) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s2.toComposeDp()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FamiliarText(titleOf(row), Modifier.weight(1f), TextRole.Row, maxLines = 2)
            if (row.kind == SessionRow.KIND_BACKGROUND) {
                FamiliarIconImage(
                    FamiliarIcon.Layers,
                    stringResource(SystemR.string.background_session),
                    colour = muted,
                )
            }
            row.lastActiveAt?.let { FamiliarText(ageText(it, context.nowMillis), role = TextRole.Meta, colour = muted) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s2.toComposeDp())) {
            val needsYou = card.icon.status == SessionStatus.NeedsYou
            val colour = if (needsYou) palette.state.waitingText else muted
            FamiliarText(stringResource(wordOf(card.activity)), role = TextRole.Meta, colour = colour)
            val place = listOfNotNull(
                folderOf(row.cwd),
                card.entry.computerLabel.takeIf { context.showsComputer },
            ).joinToString(" · ")
            FamiliarText(place, Modifier.weight(1f), TextRole.Meta, muted, maxLines = 1)
        }
        cleanName(row.waitingFor).takeIf { it.isNotEmpty() }?.let {
            FamiliarText(stringResource(SystemR.string.waiting_for, it), role = TextRole.Meta, maxLines = 2)
        }
    }
}

/** The name the person or the agent gave it, else its id; one clean line. */
@Composable
internal fun titleOf(row: SessionRow): String = cleanName(row.name)
    .ifEmpty { cleanName(row.title) }
    .ifEmpty { stringResource(SystemR.string.untitled_session) }

@Composable
private fun menuOf(entry: SessionEntry, actions: SessionListActions, onDetails: () -> Unit): List<MenuEntry> {
    val title = titleOf(entry.row)
    val folder = entry.row.cwd
    return listOfNotNull(
        MenuEntry(
            UiAction.Copy,
            stringResource(R.string.sessions_copy_title),
            { actions.onCopy(CopiedText.Plain(title)) },
        ),
        folder?.let {
            MenuEntry(
                UiAction.Copy,
                stringResource(R.string.sessions_copy_folder),
                { actions.onCopy(CopiedText.Sensitive(it)) },
            )
        },
        MenuEntry(
            UiAction.Copy,
            stringResource(R.string.sessions_copy_id),
            { actions.onCopy(CopiedText.Plain(entry.ref.sessionId.value)) },
        ),
        MenuEntry(UiAction.Details, stringResource(R.string.sessions_details), onDetails),
    )
}
