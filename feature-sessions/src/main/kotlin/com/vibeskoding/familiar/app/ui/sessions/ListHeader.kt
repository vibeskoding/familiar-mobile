package com.vibeskoding.familiar.app.ui.sessions

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.presentation.sessions.ListControls
import com.vibeskoding.familiar.app.presentation.sessions.ListEvent
import com.vibeskoding.familiar.app.presentation.sessions.SessionListUi
import com.vibeskoding.familiar.app.sessions.R
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.organise.ListGrouping
import com.vibeskoding.familiar.core.organise.ListView
import com.vibeskoding.familiar.core.text.cleanName
import com.vibeskoding.familiar.ui.system.component.AppBar
import com.vibeskoding.familiar.ui.system.component.BackAction
import com.vibeskoding.familiar.ui.system.component.Chip
import com.vibeskoding.familiar.ui.system.component.EntryChoice
import com.vibeskoding.familiar.ui.system.component.FamiliarMenu
import com.vibeskoding.familiar.ui.system.component.FieldTexts
import com.vibeskoding.familiar.ui.system.component.IconAction
import com.vibeskoding.familiar.ui.system.component.LabelledField
import com.vibeskoding.familiar.ui.system.component.MenuEntry
import com.vibeskoding.familiar.ui.system.component.PaneBar
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.icons.UiAction
import com.vibeskoding.familiar.ui.system.theme.toComposeDp
import com.vibeskoding.familiar.ui.system.R as SystemR

/** The bar of the list; it turns into a search field while the person searches (US-095.1). */
@Composable
internal fun ListHeader(ui: SessionListUi, actions: SessionListActions, onDialog: (ListDialog) -> Unit) {
    val query = ui.controls.query
    if (query != null) {
        SearchBar(query, actions.onEvent)
    } else {
        AppBar(stringResource(R.string.sessions_title), more = viewMenu(ui, actions, onDialog)) {
            if (ui.computerCount > 0) HeaderActions(actions)
        }
    }
    if (ui.computerCount > 1) ComputerChip(ui.controls, actions.onEvent)
}

@Composable
private fun HeaderActions(actions: SessionListActions) {
    val openSearch = { actions.onEvent(ListEvent.Search("")) }
    IconAction(UiAction.Search, stringResource(R.string.sessions_organise_search), openSearch)
    IconAction(UiAction.NewSession, stringResource(R.string.sessions_new_session_title), actions.onNewSession)
}

/** Back and Esc close the search and show every session again. */
@Composable
private fun SearchBar(query: String, onEvent: (ListEvent) -> Unit) {
    val field = rememberTextFieldState(query)
    val focus = remember { FocusRequester() }
    val currentOnEvent by rememberUpdatedState(onEvent)
    val close = { currentOnEvent(ListEvent.Search(null)) }
    PaneBar {
        BackAction(close)
        LabelledField(
            state = field,
            texts = FieldTexts(
                label = stringResource(R.string.sessions_organise_search),
                hint = stringResource(R.string.sessions_organise_search_hint),
            ),
            modifier = Modifier
                .weight(1f)
                .focusRequester(focus)
                .onPreviewKeyEvent { event ->
                    val isEscape = event.key == Key.Escape
                    if (isEscape && event.type == KeyEventType.KeyUp) close()
                    isEscape
                },
        )
    }
    LaunchedEffect(focus) { focus.requestFocus() }
    LaunchedEffect(field) {
        snapshotFlow { field.text.toString() }.collect { currentOnEvent(ListEvent.Search(it)) }
    }
}

/** Shows the sessions of one computer, or of all (US-100). */
@Composable
private fun ComputerChip(controls: ListControls, onEvent: (ListEvent) -> Unit) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val everyone = stringResource(R.string.sessions_organise_all_computers)
    val name = controls.computerId?.let { controls.computers[it] }?.let(::cleanName) ?: everyone
    Box(Modifier.padding(horizontal = SpacingTokens.padding.toComposeDp())) {
        Chip(name, { isOpen = true }, icon = FamiliarIcon.Computer, selected = controls.computerId != null)
        if (isOpen) {
            val all = listOf(null to everyone) + controls.computers.map { (id, label) -> id to cleanName(label) }
            FamiliarMenu(
                entries = all.map { (id, label) ->
                    val choice = if (id == controls.computerId) EntryChoice.On else EntryChoice.Off
                    MenuEntry(UiAction.Computers, label, { onEvent(ListEvent.OnlyComputer(id)) }, choice = choice)
                },
                onDismiss = { isOpen = false },
            )
        }
    }
}

/** How the list is shown, and the rest of the app (US-095.4, US-096.1). */
@Composable
private fun viewMenu(ui: SessionListUi, actions: SessionListActions, onDialog: (ListDialog) -> Unit): List<MenuEntry> {
    val controls = ui.controls
    val openTrash = ListEvent.OpenTrash(
        computers = controls.computers.keys.toList(),
        offline = ui.notices.mapTo(mutableSetOf()) { it.computerId },
    )
    val view = controls.view
    val show = { changed: ListView -> actions.onEvent(ListEvent.Show(changed)) }
    return listOf(
        MenuEntry(
            action = UiAction.GroupBy,
            label = stringResource(R.string.sessions_organise_by_status),
            onClick = { show(view.copy(grouping = ListGrouping.Status)) },
            choice = choiceOf(view.grouping == ListGrouping.Status),
        ),
        MenuEntry(
            action = UiAction.GroupByProject,
            label = stringResource(R.string.sessions_organise_by_project),
            onClick = { show(view.copy(grouping = ListGrouping.Project)) },
            choice = choiceOf(view.grouping == ListGrouping.Project),
        ),
        MenuEntry(
            action = UiAction.BackgroundOnly,
            label = stringResource(R.string.sessions_organise_background_only),
            onClick = { show(view.copy(isBackgroundOnly = !view.isBackgroundOnly)) },
            choice = choiceOf(view.isBackgroundOnly),
        ),
        MenuEntry(UiAction.Sort, stringResource(R.string.sessions_organise_sort_action), { onDialog(ListDialog.Sort) }),
        MenuEntry(
            action = UiAction.GroupBy,
            label = stringResource(R.string.sessions_organise_groups_action),
            onClick = { onDialog(ListDialog.Groups) },
        ),
        MenuEntry(
            action = UiAction.Unarchive,
            label = stringResource(R.string.sessions_trash_menu),
            onClick = { actions.onEvent(openTrash) },
        ),
        MenuEntry(UiAction.Refresh, stringResource(SystemR.string.refresh), actions.onRefresh),
        MenuEntry(UiAction.Computers, stringResource(SystemR.string.computers), actions.onComputers),
        MenuEntry(UiAction.Settings, stringResource(R.string.sessions_settings), actions.onSettings),
    )
}

private fun choiceOf(isChosen: Boolean): EntryChoice = if (isChosen) EntryChoice.On else EntryChoice.Off
