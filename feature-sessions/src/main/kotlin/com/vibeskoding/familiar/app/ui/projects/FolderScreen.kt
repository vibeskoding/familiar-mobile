package com.vibeskoding.familiar.app.ui.projects

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import com.vibeskoding.familiar.app.presentation.projects.FolderRow
import com.vibeskoding.familiar.app.presentation.projects.FolderRowKind
import com.vibeskoding.familiar.app.presentation.projects.FolderUi
import com.vibeskoding.familiar.app.sessions.R
import com.vibeskoding.familiar.core.design.RowTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.text.cleanName
import com.vibeskoding.familiar.ui.system.component.ActionRow
import com.vibeskoding.familiar.ui.system.component.AppBar
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.Chip
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarIconImage
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.FieldTexts
import com.vibeskoding.familiar.ui.system.component.LabelledField
import com.vibeskoding.familiar.ui.system.component.RowTexts
import com.vibeskoding.familiar.ui.system.component.SectionHeader
import com.vibeskoding.familiar.ui.system.component.SwitchRow
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** Browses to a folder of [computer] and uses it (SC-12, US-045). The button stays above the keyboard. */
@Composable
internal fun FolderScreen(ui: FolderUi, computer: String, actions: FolderActions, modifier: Modifier = Modifier) {
    val text = rememberTextFieldState()
    val onType by rememberUpdatedState(actions.onType)
    LaunchedEffect(text) { snapshotFlow { text.text.toString() }.collect { onType(it) } }
    val open = { path: String ->
        text.clearText()
        actions.onOpen(path)
    }
    val gap = SpacingTokens.padding.toComposeDp()
    Column(modifier.fillMaxSize()) {
        AppBar(stringResource(R.string.sessions_folders_title), subtitle = cleanName(computer), onBack = actions.onBack)
        Steps(ui, open)
        PathField(text, ui, actions)
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            projects(ui, open)
            folders(ui, open)
            item(key = "hidden") {
                SwitchRow(
                    texts = RowTexts(stringResource(R.string.sessions_folders_show_hidden)),
                    checked = ui.showsHidden,
                    onChange = { actions.onToggleHidden() },
                )
            }
        }
        FamiliarButton(
            label = stringResource(R.string.sessions_folders_use),
            onClick = { ui.folder?.let(actions.onUse) },
            modifier = Modifier.fillMaxWidth().padding(gap),
            weight = ButtonWeight.Primary,
            enabled = ui.folder != null,
        )
    }
}

/** The path as buttons, the open folder last. */
@Composable
private fun Steps(ui: FolderUi, onOpen: (String) -> Unit) {
    val scroll = rememberScrollState()
    LaunchedEffect(ui.folder) { scroll.scrollTo(scroll.maxValue) }
    Row(
        modifier = Modifier.horizontalScroll(scroll).padding(horizontal = SpacingTokens.padding.toComposeDp()),
        horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s1.toComposeDp()),
    ) {
        ui.steps.forEach { step ->
            Chip(cleanName(step.name), onClick = { onOpen(step.path) }, selected = step.path == ui.folder)
        }
    }
}

@Composable
private fun PathField(text: TextFieldState, ui: FolderUi, actions: FolderActions) = LabelledField(
    state = text,
    texts = FieldTexts(
        label = stringResource(R.string.sessions_folders_filter),
        hint = stringResource(R.string.sessions_folders_filter_hint),
        problem = ui.problem?.let { problemText(it) },
    ),
    modifier = Modifier.padding(horizontal = SpacingTokens.padding.toComposeDp()),
    keyboard = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Done),
    onSubmit = { actions.onSubmit(text.text.toString()) { text.clearText() } },
)

private fun LazyListScope.projects(ui: FolderUi, onOpen: (String) -> Unit) {
    if (ui.projects.isEmpty()) return
    item(key = "projects") { SectionHeader(stringResource(R.string.sessions_folders_projects)) }
    items(ui.projects, key = { "project ${it.ref.folder}" }) { project ->
        ActionRow(
            texts = RowTexts(nameOf(project.ref.folder), placeOf(project, computer = null), FamiliarIcon.Folder),
            onClick = { onOpen(project.ref.folder) },
        )
    }
}

private fun LazyListScope.folders(ui: FolderUi, onOpen: (String) -> Unit) {
    val rows = ui.rows
    item(key = "folders") { SectionHeader(ui.folder?.let { nameOf(it) }.orEmpty()) }
    when {
        rows == null -> if (ui.problem == null) {
            item(key = "loading") { Note(stringResource(R.string.sessions_folders_loading)) }
        }

        rows.none { it.kind != FolderRowKind.File } && ui.problem == null -> item(key = "none") {
            Note(
                if (ui.query.isEmpty()) {
                    stringResource(R.string.sessions_folders_empty)
                } else {
                    stringResource(R.string.sessions_folders_no_match, ui.query)
                },
            )
        }
    }
    items(rows.orEmpty(), key = { it.path }, contentType = { it.kind }) { row -> Entry(row, onOpen) }
}

@Composable
private fun Note(text: String) = FamiliarText(
    text = text,
    modifier = Modifier.padding(SpacingTokens.padding.toComposeDp()),
    role = TextRole.Meta,
    colour = FamiliarTheme.palette.surface.foregroundMuted,
)

@Composable
private fun Entry(row: FolderRow, onOpen: (String) -> Unit) {
    val name = cleanName(row.name)
    val texts = when (row.kind) {
        FolderRowKind.Folder -> RowTexts(name, icon = FamiliarIcon.Folder)

        FolderRowKind.LinkedFolder ->
            RowTexts(name, stringResource(R.string.sessions_folders_link), FamiliarIcon.OpenInNew)

        FolderRowKind.Locked -> RowTexts(name, stringResource(R.string.sessions_folders_not_allowed), FamiliarIcon.Lock)

        FolderRowKind.File -> RowTexts(name)
    }
    if (row.canOpen) {
        ActionRow(texts, onClick = { onOpen(row.path) })
    } else {
        PlainRow(texts)
    }
}

/** A row that cannot be chosen: a file, or a folder this account may not read. */
@Composable
private fun PlainRow(texts: RowTexts) {
    val muted = FamiliarTheme.palette.surface.foregroundMuted
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = RowTokens.oneLine.toComposeDp())
            .padding(SpacingTokens.padding.toComposeDp(), SpacingTokens.s1.toComposeDp())
            .semantics(mergeDescendants = true) { disabled() },
        horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s3.toComposeDp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        texts.icon?.let { FamiliarIconImage(it, label = null, colour = muted) }
        Column(Modifier.weight(1f)) {
            FamiliarText(texts.title, role = TextRole.Row, colour = muted)
            texts.help?.let { FamiliarText(it, role = TextRole.Meta, colour = muted) }
        }
    }
}
