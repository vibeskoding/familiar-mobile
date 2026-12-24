package com.vibeskoding.familiar.app.ui.projects

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.presentation.projects.NewSessionUi
import com.vibeskoding.familiar.app.sessions.R
import com.vibeskoding.familiar.core.project.ProjectRef
import com.vibeskoding.familiar.core.text.cleanName
import com.vibeskoding.familiar.ui.system.component.PickerItem
import com.vibeskoding.familiar.ui.system.component.PickerSheet
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon

private const val BROWSE = "browse:"

/** The key of a project in the picker; it cannot meet the one of a computer, which starts with a word. */
private fun keyOf(project: ProjectRef): String = "${project.computerId}:${project.folder}"

/** Switches the current project (SC-76): every known one, then one row for each computer to look for another folder. */
@Composable
internal fun ProjectPicker(
    ui: NewSessionUi,
    onPick: (ProjectRef) -> Unit,
    onBrowse: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val projects = ui.projects.orEmpty()
    val rows = projects.map { project ->
        val place = placeOf(project, ui.labels[project.ref.computerId]?.let(::cleanName))
        val icon = if (project.isPinned) FamiliarIcon.Keep else FamiliarIcon.Folder
        PickerItem(keyOf(project.ref), cleanName(project.name), place, icon)
    }
    val browse = ui.labels.map { (id, label) ->
        val text = stringResource(R.string.sessions_projects_browse, cleanName(label))
        PickerItem("$BROWSE$id", text, icon = FamiliarIcon.FolderOpen)
    }
    PickerSheet(
        title = stringResource(R.string.sessions_projects_switch),
        items = rows + browse,
        onPick = { key ->
            val computer = key.takeIf { it.startsWith(BROWSE) }?.removePrefix(BROWSE)?.toLongOrNull()
            if (computer != null) onBrowse(computer) else projects.find { keyOf(it.ref) == key }?.let { onPick(it.ref) }
        },
        onDismiss = onDismiss,
        selected = ui.target?.let(::keyOf),
    )
}
