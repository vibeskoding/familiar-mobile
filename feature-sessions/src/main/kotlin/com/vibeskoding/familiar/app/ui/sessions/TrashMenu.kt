package com.vibeskoding.familiar.app.ui.sessions

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.presentation.sessions.ListEvent
import com.vibeskoding.familiar.app.presentation.sessions.isOpenElsewhere
import com.vibeskoding.familiar.app.sessions.R
import com.vibeskoding.familiar.core.organise.OverviewCard
import com.vibeskoding.familiar.ui.system.component.EntryWeight
import com.vibeskoding.familiar.ui.system.component.MenuEntry
import com.vibeskoding.familiar.ui.system.icons.UiAction

/** Deleting asks first; a session that an editor or a terminal runs is not offered (US-142). */
@Composable
internal fun deleteEntry(card: OverviewCard, context: RowContext, targets: MenuTargets): MenuEntry? {
    val entry = card.entry
    if (isOpenElsewhere(entry.row)) return null
    val isReachable = entry.ref.computerId !in context.offline && entry.ref !in context.changing
    val reason = stringResource(R.string.sessions_organise_needs_connection)
    return MenuEntry(
        action = UiAction.Delete,
        label = withReason(stringResource(R.string.sessions_trash_delete), reason.takeUnless { isReachable }),
        onClick = { targets.actions.onEvent(ListEvent.AskDelete(listOf(entry))) },
        weight = EntryWeight.Danger,
        enabled = isReachable,
    )
}

/** Every session of a part that no editor or terminal runs; asked first, and destructive last (US-142.2). */
@Composable
internal fun deleteAllEntry(cards: List<OverviewCard>, context: RowContext, actions: SessionListActions): MenuEntry? {
    val ours = cards.map { it.entry }.filter { !isOpenElsewhere(it.row) && it.ref.computerId !in context.offline }
    if (ours.isEmpty()) return null
    return MenuEntry(
        action = UiAction.Delete,
        label = stringResource(R.string.sessions_trash_delete_all),
        onClick = { actions.onEvent(ListEvent.AskDelete(ours)) },
        weight = EntryWeight.Danger,
    )
}

/** Only a background session that runs has output to show (US-097.3). */
@Composable
internal fun outputEntry(card: OverviewCard, context: RowContext, targets: MenuTargets): MenuEntry? {
    val entry = card.entry
    if (!isStoppable(entry.row)) return null
    val isReachable = entry.ref.computerId !in context.offline
    return MenuEntry(
        action = UiAction.RecentOutput,
        label = stringResource(R.string.sessions_output_menu),
        onClick = { targets.actions.onEvent(ListEvent.ShowOutput(entry)) },
        enabled = isReachable,
    )
}
