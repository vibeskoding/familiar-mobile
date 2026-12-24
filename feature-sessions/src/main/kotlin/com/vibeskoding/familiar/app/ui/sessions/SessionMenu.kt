package com.vibeskoding.familiar.app.ui.sessions

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.presentation.sessions.ListEvent
import com.vibeskoding.familiar.app.sessions.R
import com.vibeskoding.familiar.core.organise.OverviewCard
import com.vibeskoding.familiar.core.project.tidyPath
import com.vibeskoding.familiar.core.session.ArchiveMark
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.session.isBusy
import com.vibeskoding.familiar.core.session.isHeldElsewhere
import com.vibeskoding.familiar.ui.system.component.EntryWeight
import com.vibeskoding.familiar.ui.system.component.MenuEntry
import com.vibeskoding.familiar.ui.system.icons.UiAction

/**
 * The menu of one session (SC-19): what changes it on the computer, what the phone keeps about it, copies and details,
 * and last what ends it. What makes no sense for the session is left out; what it could do at another moment is off,
 * with the reason.
 */
@Composable
internal fun menuOf(card: OverviewCard, context: RowContext, targets: MenuTargets): List<MenuEntry> =
    computerEntries(card, context, targets) + phoneEntries(card, targets) +
        copyEntries(card, targets.actions) + endEntries(card, context, targets) +
        MenuEntry(UiAction.Details, stringResource(R.string.sessions_details), targets.onDetails)

@Composable
private fun computerEntries(card: OverviewCard, context: RowContext, targets: MenuTargets): List<MenuEntry> {
    val entry = card.entry
    val reason = reasonAgainst(card, context)
    val project = context.projects[entry.ref.computerId]
    val isElsewhere = project != null && tidyPath(entry.row.cwd.orEmpty()) != tidyPath(project)
    return listOfNotNull(
        MenuEntry(
            action = UiAction.Rename,
            label = withReason(stringResource(R.string.sessions_organise_rename), reason),
            onClick = { targets.onDialog(ListDialog.RenameSession(entry)) },
            enabled = reason == null,
        ),
        project?.takeIf { isElsewhere }?.let { folder ->
            MenuEntry(
                action = UiAction.Move,
                label = withReason(stringResource(R.string.sessions_organise_move_here), reason),
                onClick = { move(entry, folder, targets) },
                enabled = reason == null,
            )
        },
        MenuEntry(
            action = UiAction.Move,
            label = withReason(stringResource(R.string.sessions_organise_move), reason),
            onClick = { move(entry, folder = null, targets) },
            enabled = reason == null,
        ),
        dismissEntry(card, context, targets),
    )
}

/** Asks first when a process of the session has to end for it. Without a [folder] the person looks for one. */
private fun move(entry: SessionEntry, folder: String?, targets: MenuTargets) = when {
    isStoppable(entry.row) -> targets.onDialog(ListDialog.StopAndMove(entry, folder))
    folder != null -> targets.actions.onEvent(ListEvent.Move(entry, folder))
    else -> targets.actions.onMove(entry)
}

/** Takes the session off the background list; the conversation stays, and for a while the session comes back. */
@Composable
private fun dismissEntry(card: OverviewCard, context: RowContext, targets: MenuTargets): MenuEntry? {
    val row = card.entry.row
    if (row.kind != SessionRow.KIND_BACKGROUND) return null
    val reason = when {
        card.entry.ref.computerId in context.offline -> stringResource(R.string.sessions_organise_needs_connection)
        isBusy(row) -> stringResource(R.string.sessions_organise_stop_first)
        else -> null
    }
    return MenuEntry(
        action = UiAction.Close,
        label = withReason(stringResource(R.string.sessions_organise_dismiss), reason),
        onClick = { targets.actions.onEvent(ListEvent.Dismiss(card.entry)) },
        enabled = reason == null,
    )
}

/** Why the session cannot be renamed or moved at this moment, or null when it can. */
@Composable
private fun reasonAgainst(card: OverviewCard, context: RowContext): String? {
    val row = card.entry.row
    val id = when {
        card.entry.ref.computerId in context.offline -> R.string.sessions_organise_needs_connection
        card.entry.ref.computerId in context.withoutBackground -> R.string.sessions_organise_no_background
        isHeldElsewhere(row) -> R.string.sessions_organise_held_elsewhere
        isBusy(row) -> R.string.sessions_organise_when_idle
        card.entry.ref in context.changing -> R.string.sessions_organise_changing
        else -> null
    }
    return id?.let { stringResource(it) }
}

@Composable
internal fun withReason(label: String, reason: String?): String =
    if (reason == null) label else stringResource(R.string.sessions_organise_with_reason, label, reason)

@Composable
private fun phoneEntries(card: OverviewCard, targets: MenuTargets): List<MenuEntry> {
    val session = listOf(card.entry.ref)
    val onEvent = targets.actions.onEvent
    val isArchived = card.mark == ArchiveMark.Archived
    val archiveLabel = if (isArchived) R.string.sessions_organise_unarchive else R.string.sessions_organise_archive
    return listOfNotNull(
        MenuEntry(
            action = UiAction.GroupBy,
            label = stringResource(R.string.sessions_organise_move_to_group),
            onClick = { targets.onDialog(ListDialog.PickGroup(session, card.group)) },
        ),
        card.group?.let {
            MenuEntry(
                action = UiAction.Close,
                label = stringResource(R.string.sessions_organise_leave_group),
                onClick = { onEvent(ListEvent.Assign(session, groupId = null)) },
            )
        },
        MenuEntry(
            action = if (isArchived) UiAction.Unarchive else UiAction.Archive,
            label = stringResource(archiveLabel),
            onClick = { onEvent(if (isArchived) ListEvent.Unarchive(session) else ListEvent.Archive(session)) },
        ),
    )
}

@Composable
private fun copyEntries(card: OverviewCard, actions: SessionListActions): List<MenuEntry> {
    val title = titleOf(card.entry.row)
    val copies = listOfNotNull(
        R.string.sessions_copy_title to CopiedText.Plain(title),
        card.entry.row.cwd?.let { R.string.sessions_copy_folder to CopiedText.Sensitive(it) },
        R.string.sessions_copy_id to CopiedText.Plain(card.entry.ref.sessionId.value),
    )
    return copies.map { (label, text) -> MenuEntry(UiAction.Copy, stringResource(label), { actions.onCopy(text) }) }
}

/** Only for a session whose process Familiar may end: one that runs in the background. */
@Composable
private fun endEntries(card: OverviewCard, context: RowContext, targets: MenuTargets): List<MenuEntry> =
    listOfNotNull(outputEntry(card, context, targets)) + processEntries(card, context, targets) +
        listOfNotNull(deleteEntry(card, context, targets))

@Composable
private fun processEntries(card: OverviewCard, context: RowContext, targets: MenuTargets): List<MenuEntry> {
    val entry = card.entry
    if (!isStoppable(entry.row)) return emptyList()
    val isReachable = entry.ref.computerId !in context.offline && entry.ref !in context.changing
    return listOf(
        MenuEntry(
            action = UiAction.Refresh,
            label = stringResource(R.string.sessions_organise_restart),
            onClick = { targets.actions.onEvent(ListEvent.Restart(entry)) },
            enabled = isReachable,
        ),
        MenuEntry(
            action = UiAction.EndSession,
            label = stringResource(R.string.sessions_organise_stop),
            onClick = { targets.actions.onEvent(ListEvent.Stop(listOf(entry))) },
            enabled = isReachable,
        ),
        MenuEntry(
            action = UiAction.EndSession,
            label = stringResource(R.string.sessions_organise_kill),
            onClick = { targets.onDialog(ListDialog.Kill(listOf(entry))) },
            weight = EntryWeight.Danger,
            enabled = isReachable,
        ),
    )
}

/** True for a background session with a process. */
internal fun isStoppable(row: SessionRow): Boolean =
    row.kind == SessionRow.KIND_BACKGROUND && row.hasProcess && !isHeldElsewhere(row)
