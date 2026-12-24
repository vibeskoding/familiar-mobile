package com.vibeskoding.familiar.app.ui.sessions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.selectAll
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import com.vibeskoding.familiar.app.presentation.sessions.ListControls
import com.vibeskoding.familiar.app.presentation.sessions.ListEvent
import com.vibeskoding.familiar.app.sessions.R
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.organise.ListSort
import com.vibeskoding.familiar.core.organise.SessionGroup
import com.vibeskoding.familiar.core.organise.nameOf
import com.vibeskoding.familiar.core.project.ProjectRef
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.isBusy
import com.vibeskoding.familiar.core.text.cleanName
import com.vibeskoding.familiar.ui.system.component.ActionRow
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.ConfirmDialog
import com.vibeskoding.familiar.ui.system.component.ConfirmTexts
import com.vibeskoding.familiar.ui.system.component.ContentSheet
import com.vibeskoding.familiar.ui.system.component.EntryWeight
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.FieldTexts
import com.vibeskoding.familiar.ui.system.component.LabelledField
import com.vibeskoding.familiar.ui.system.component.MenuEntry
import com.vibeskoding.familiar.ui.system.component.MoreActions
import com.vibeskoding.familiar.ui.system.component.PickerItem
import com.vibeskoding.familiar.ui.system.component.PickerSheet
import com.vibeskoding.familiar.ui.system.component.RowTexts
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.icons.UiAction
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp
import com.vibeskoding.familiar.ui.system.R as SystemR

private const val NO_GROUP = "none"
private const val NEW_GROUP = "new"

/** What the list asks the person in a panel above it. */
internal sealed interface ListDialog {
    data class RenameSession(val session: SessionEntry) : ListDialog

    /** Moves [session], whose idle process ends first, to [folder]; for null the person looks for a folder then. */
    data class StopAndMove(val session: SessionEntry, val folder: String?) : ListDialog

    data class RenameGroup(val group: SessionGroup) : ListDialog

    /** Asks for the short name of [project], which is called [name] now. */
    data class NameProject(val project: ProjectRef, val name: String) : ListDialog

    /** Makes a group and puts [sessions] into it. */
    data class NewGroup(val sessions: List<SessionRef>) : ListDialog

    data class PickGroup(val sessions: List<SessionRef>, val current: SessionGroup?) : ListDialog

    data class Kill(val sessions: List<SessionEntry>) : ListDialog

    data object Groups : ListDialog

    data object Sort : ListDialog
}

/** Draws [dialog]; [onOpen] shows another one in its place, and null none. */
@Composable
internal fun ListDialogs(
    dialog: ListDialog,
    controls: ListControls,
    actions: SessionListActions,
    onOpen: (ListDialog?) -> Unit,
) {
    val close = { onOpen(null) }
    val onEvent = actions.onEvent
    when (dialog) {
        is ListDialog.RenameSession -> {
            val note = stringResource(R.string.sessions_organise_ends_process)
            NameDialog(
                title = stringResource(R.string.sessions_organise_rename_session),
                name = nameOf(dialog.session.row),
                onClose = close,
                note = note.takeIf { isStoppable(dialog.session.row) },
            ) {
                onEvent(ListEvent.Rename(dialog.session, it))
            }
        }

        is ListDialog.StopAndMove -> StopAndMoveDialog(dialog.session, close) {
            if (dialog.folder == null) {
                actions.onMove(dialog.session)
            } else {
                onEvent(ListEvent.Move(dialog.session, dialog.folder))
            }
        }

        is ListDialog.RenameGroup ->
            NameDialog(stringResource(R.string.sessions_organise_rename_group), dialog.group.name, close) {
                onEvent(ListEvent.RenameGroup(dialog.group, it))
            }

        is ListDialog.NameProject ->
            NameDialog(stringResource(R.string.sessions_project_alias), dialog.name, close, isNeeded = false) {
                onEvent(ListEvent.NameProject(dialog.project, it))
            }

        is ListDialog.NewGroup -> NameDialog(stringResource(R.string.sessions_organise_new_group), "", close) {
            onEvent(ListEvent.NewGroup(it, dialog.sessions))
        }

        is ListDialog.PickGroup -> GroupPicker(dialog, controls.groups, onEvent, onOpen)

        is ListDialog.Kill -> KillDialog(dialog.sessions, close) { onEvent(ListEvent.Stop(dialog.sessions)) }

        ListDialog.Groups -> GroupsSheet(controls.groups, onEvent, onOpen)

        ListDialog.Sort -> SortPicker(controls.view.sort, close) {
            onEvent(ListEvent.Show(controls.view.copy(sort = it)))
        }
    }
}

/** Asks for a name (SC-54). Any name is good that has a visible character, and any at all when none [isNeeded]. */
@Composable
private fun NameDialog(
    title: String,
    name: String,
    onClose: () -> Unit,
    isNeeded: Boolean = true,
    note: String? = null,
    onName: (String) -> Unit,
) {
    val field = rememberTextFieldState(name)
    val focus = remember { FocusRequester() }
    var isRefused by remember { mutableStateOf(false) }
    val save = {
        val typed = field.text.toString()
        isRefused = isNeeded && cleanName(typed).isEmpty()
        if (!isRefused) {
            onClose()
            onName(typed)
        }
    }
    val problem = if (isRefused) stringResource(R.string.sessions_organise_enter_name) else null
    val gap = SpacingTokens.s3.toComposeDp()
    ContentSheet(title, onClose) {
        Column(Modifier.fillMaxWidth().padding(SpacingTokens.padding.toComposeDp()), Arrangement.spacedBy(gap)) {
            LabelledField(
                state = field,
                texts = FieldTexts(stringResource(R.string.sessions_organise_name), problem = problem),
                modifier = Modifier.focusRequester(focus),
                keyboard = KeyboardOptions(imeAction = ImeAction.Done),
                onSubmit = save,
            )
            note?.let { FamiliarText(it, role = TextRole.Meta) }
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(gap, Alignment.End)) {
                FamiliarButton(stringResource(SystemR.string.cancel), onClose)
                FamiliarButton(stringResource(R.string.sessions_organise_save), save, weight = ButtonWeight.Primary)
            }
        }
    }
    LaunchedEffect(focus) {
        focus.requestFocus()
        field.edit { selectAll() }
    }
}

@Composable
private fun GroupPicker(
    dialog: ListDialog.PickGroup,
    groups: List<SessionGroup>,
    onEvent: (ListEvent) -> Unit,
    onOpen: (ListDialog?) -> Unit,
) {
    val rows = groups.map { PickerItem(it.id, it.name, icon = FamiliarIcon.Layers) }
    val none = PickerItem(NO_GROUP, stringResource(R.string.sessions_organise_no_group))
    val new = PickerItem(NEW_GROUP, stringResource(R.string.sessions_organise_new_group), icon = FamiliarIcon.Add)
    PickerSheet(
        title = stringResource(R.string.sessions_organise_pick_group),
        items = listOf(none) + rows + new,
        onPick = { key ->
            if (key == NEW_GROUP) {
                onOpen(ListDialog.NewGroup(dialog.sessions))
            } else {
                onOpen(null)
                onEvent(ListEvent.Assign(dialog.sessions, key.takeUnless { it == NO_GROUP }))
            }
        },
        onDismiss = { onOpen(null) },
        selected = dialog.current?.id ?: NO_GROUP,
    )
}

/** The person's own groups (SC-53). Deleting one asks nothing, because it can be undone. */
@Composable
private fun GroupsSheet(groups: List<SessionGroup>, onEvent: (ListEvent) -> Unit, onOpen: (ListDialog?) -> Unit) {
    ContentSheet(stringResource(R.string.sessions_organise_groups), onDismiss = { onOpen(null) }) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            if (groups.isEmpty()) {
                FamiliarText(
                    text = stringResource(R.string.sessions_organise_no_groups_yet),
                    modifier = Modifier.padding(SpacingTokens.padding.toComposeDp()),
                )
            }
            groups.forEach { group ->
                val rename = { onOpen(ListDialog.RenameGroup(group)) }
                ActionRow(RowTexts(group.name, icon = FamiliarIcon.Layers), rename) {
                    MoreActions(groupActions(group, onEvent, onOpen))
                }
            }
            ActionRow(
                texts = RowTexts(stringResource(R.string.sessions_organise_new_group), icon = FamiliarIcon.Add),
                onClick = { onOpen(ListDialog.NewGroup(emptyList())) },
            )
        }
    }
}

@Composable
internal fun groupActions(
    group: SessionGroup,
    onEvent: (ListEvent) -> Unit,
    onOpen: (ListDialog?) -> Unit,
): List<MenuEntry> = listOf(
    MenuEntry(
        action = UiAction.Rename,
        label = stringResource(R.string.sessions_organise_rename_group_action),
        onClick = { onOpen(ListDialog.RenameGroup(group)) },
    ),
    MenuEntry(
        action = UiAction.Delete,
        label = stringResource(R.string.sessions_organise_delete_group),
        onClick = { onEvent(ListEvent.DeleteGroup(group)) },
        weight = EntryWeight.Danger,
    ),
)

@Composable
private fun SortPicker(current: ListSort, onClose: () -> Unit, onPick: (ListSort) -> Unit) = PickerSheet(
    title = stringResource(R.string.sessions_organise_sort),
    items = ListSort.entries.map { PickerItem(it.name, stringResource(wordOf(it))) },
    onPick = { key ->
        onClose()
        ListSort.entries.find { it.name == key }?.let(onPick)
    },
    onDismiss = onClose,
    selected = current.name,
)

internal fun wordOf(sort: ListSort): Int = when (sort) {
    ListSort.NameUp -> R.string.sessions_sort_name_up
    ListSort.NameDown -> R.string.sessions_sort_name_down
    ListSort.NewestFirst -> R.string.sessions_sort_newest
    ListSort.OldestFirst -> R.string.sessions_sort_oldest
    ListSort.NeedsYouFirst -> R.string.sessions_sort_needs_you_first
    ListSort.NeedsYouLast -> R.string.sessions_sort_needs_you_last
}

/** Asks before the idle process of a session ends, because work it left in the background ends too (US-099.2). */
@Composable
private fun StopAndMoveDialog(session: SessionEntry, onClose: () -> Unit, onConfirm: () -> Unit) = ConfirmDialog(
    texts = ConfirmTexts(
        title = stringResource(R.string.sessions_organise_move_title, titleOf(session.row)),
        body = stringResource(R.string.sessions_organise_ends_process),
        confirm = stringResource(R.string.sessions_organise_stop_and_move),
    ),
    onConfirm = {
        onClose()
        onConfirm()
    },
    onCancel = onClose,
)

/** Names the session, or how many and which of them work (SC-58). */
@Composable
private fun KillDialog(sessions: List<SessionEntry>, onClose: () -> Unit, onConfirm: () -> Unit) {
    val single = sessions.singleOrNull()
    val working = sessions.filter { isBusy(it.row) }
    val untitled = stringResource(SystemR.string.untitled_session)
    val body = if (single != null || working.isEmpty()) {
        stringResource(R.string.sessions_organise_kill_body)
    } else {
        val names = working.joinToString { nameOf(it.row).ifEmpty { untitled } }
        pluralStringResource(R.plurals.sessions_organise_kill_working, working.size, working.size, names)
    }
    val title = if (single != null) {
        stringResource(R.string.sessions_organise_kill_title, nameOf(single.row).ifEmpty { untitled })
    } else {
        pluralStringResource(R.plurals.sessions_organise_kill_all_title, sessions.size, sessions.size)
    }
    ConfirmDialog(
        texts = ConfirmTexts(title, body, stringResource(R.string.sessions_organise_kill_confirm)),
        onConfirm = {
            onClose()
            onConfirm()
        },
        onCancel = onClose,
    )
}
