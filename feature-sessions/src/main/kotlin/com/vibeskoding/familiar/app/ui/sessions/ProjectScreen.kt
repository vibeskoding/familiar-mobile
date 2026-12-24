package com.vibeskoding.familiar.app.ui.sessions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.presentation.sessions.ListEvent
import com.vibeskoding.familiar.app.presentation.sessions.ProjectUi
import com.vibeskoding.familiar.app.presentation.sessions.SessionListUi
import com.vibeskoding.familiar.app.sessions.R
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.project.ProjectRef
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.text.cleanName
import com.vibeskoding.familiar.ui.system.component.AppBar
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.MenuEntry
import com.vibeskoding.familiar.ui.system.icons.UiAction
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp
import com.vibeskoding.familiar.ui.system.R as SystemR

/** One project (SC-11): where it is, what can be opened in it, and its sessions by folder. */
@Composable
internal fun ProjectScreen(
    page: ProjectUi,
    actions: SessionListActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (project, ui) = page
    var dialog by remember { mutableStateOf<ListDialog?>(null) }
    val name = contextOf(ui).nameOf(project.computerId, project.folder) ?: cleanName(project.folder)
    val computer = ui.controls.computers[project.computerId]?.let(::cleanName)
    Column(modifier.fillMaxSize()) {
        val menu = projectMenu(ui, project, name, actions) { dialog = it }
        AppBar(name, subtitle = computer, onBack = onBack, more = menu)
        ProjectHead(ui, project, actions)
        val sections = ui.sections
        when {
            sections == null -> CentredText(stringResource(SystemR.string.loading_sessions))
            sections.isEmpty() -> CentredText(stringResource(R.string.sessions_project_empty))
            else -> SessionSections(ui, sections, actions) { dialog = it }
        }
    }
    dialog?.let { ListDialogs(it, ui.controls, actions) { next -> dialog = next } }
}

/** The whole path, and what opens there. Files and changes belong to a session, so they need one in the folder. */
@Composable
private fun ProjectHead(ui: SessionListUi, project: ProjectRef, actions: SessionListActions) {
    val gap = SpacingTokens.s2.toComposeDp()
    val session = sessionIn(ui, project)
    Column(
        modifier = Modifier.fillMaxWidth().padding(SpacingTokens.padding.toComposeDp()),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        val muted = FamiliarTheme.palette.surface.foregroundMuted
        FamiliarText(cleanName(project.folder), role = TextRole.Meta, colour = muted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(gap)) {
            FamiliarButton(
                label = stringResource(R.string.sessions_new_session_title),
                onClick = { actions.onNewSessionIn(project) },
                weight = ButtonWeight.Primary,
            )
            if (session != null) {
                val tools = listOf(
                    R.string.sessions_project_files to ProjectTool.Files,
                    R.string.sessions_project_changes to ProjectTool.Changes,
                )
                tools.forEach { (label, tool) ->
                    FamiliarButton(stringResource(label), { actions.onTool(tool, session) })
                }
            }
        }
    }
}

/** The newest session that runs in the project folder itself, whose files are those of the project. */
private fun sessionIn(ui: SessionListUi, project: ProjectRef): SessionRef? {
    val context = contextOf(ui)
    val inFolder = ui.sections.orEmpty().flatMap { it.cards }.map { it.entry }
        .filter { context.isIn(it.row.cwd, project) }
    return inFolder.maxByOrNull { it.row.lastActiveAt ?: Long.MIN_VALUE }?.ref
}

@Composable
private fun projectMenu(
    ui: SessionListUi,
    project: ProjectRef,
    name: String,
    actions: SessionListActions,
    onDialog: (ListDialog) -> Unit,
): List<MenuEntry> {
    val isPinned = project in ui.controls.pinned
    val isCurrent = contextOf(ui).isIn(ui.controls.projects[project.computerId], project)
    val onEvent = actions.onEvent
    return listOfNotNull(
        MenuEntry(
            action = UiAction.Computers,
            label = stringResource(R.string.sessions_project_set_current),
            onClick = { onEvent(ListEvent.ChooseProject(project)) },
        ).takeUnless { isCurrent },
        MenuEntry(
            action = if (isPinned) UiAction.Close else UiAction.Save,
            label = stringResource(if (isPinned) R.string.sessions_project_unpin else R.string.sessions_project_pin),
            onClick = { onEvent(if (isPinned) ListEvent.UnpinProject(project) else ListEvent.PinProject(project)) },
        ),
        MenuEntry(
            action = UiAction.Rename,
            label = stringResource(R.string.sessions_project_alias_action),
            onClick = { onDialog(ListDialog.NameProject(project, name)) },
        ),
        MenuEntry(
            action = UiAction.Copy,
            label = stringResource(R.string.sessions_copy_folder),
            onClick = { actions.onCopy(CopiedText.Sensitive(project.folder)) },
        ),
    )
}

@Composable
private fun CentredText(text: String) =
    Box(Modifier.fillMaxSize().padding(SpacingTokens.padding.toComposeDp()), Alignment.Center) { FamiliarText(text) }
