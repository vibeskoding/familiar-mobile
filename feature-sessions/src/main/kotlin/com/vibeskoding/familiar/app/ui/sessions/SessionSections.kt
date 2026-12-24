package com.vibeskoding.familiar.app.ui.sessions

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.vibeskoding.familiar.app.presentation.sessions.ListEvent
import com.vibeskoding.familiar.app.presentation.sessions.SessionListUi
import com.vibeskoding.familiar.app.sessions.R
import com.vibeskoding.familiar.core.design.RowTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.organise.ListHeading
import com.vibeskoding.familiar.core.organise.OverviewSection
import com.vibeskoding.familiar.core.project.ProjectRef
import com.vibeskoding.familiar.core.session.SessionSection
import com.vibeskoding.familiar.core.text.cleanName
import com.vibeskoding.familiar.ui.system.component.EntryWeight
import com.vibeskoding.familiar.ui.system.component.FamiliarIconImage
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.MenuButton
import com.vibeskoding.familiar.ui.system.component.MenuEntry
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.icons.UiAction
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp
import com.vibeskoding.familiar.ui.system.R as SystemR

/** Which parts the person opened or closed; every part but the archive starts open, and all of them in a search. */
private class OpenParts(
    val isOpen: (ListHeading) -> Boolean,
    val toggle: (ListHeading) -> Unit,
    val setAll: (Boolean) -> Unit,
)

@Composable
internal fun SessionSections(
    ui: SessionListUi,
    sections: List<OverviewSection>,
    actions: SessionListActions,
    onDialog: (ListDialog) -> Unit,
) {
    val open = rememberOpenParts(isSearching = ui.search != null, sections)
    val context = contextOf(ui)
    LazyColumn(Modifier.fillMaxSize()) {
        sections.forEach { section ->
            val name = keyOf(section.heading)
            stickyHeader(key = name, contentType = "header") {
                val menu = sectionMenu(section, open, SectionTargets(context, actions, onDialog))
                SectionHead(section, titleOf(section.heading, context), open, menu)
            }
            if (open.isOpen(section.heading)) {
                items(
                    items = section.cards,
                    key = { "${it.entry.ref.computerId}/${it.entry.ref.sessionId.value}" },
                    contentType = { "session" },
                ) { card -> SessionListRow(card, context, actions, onDialog) }
            }
        }
    }
}

/** The changes of a search are its own: the list looks as before when it ends. */
@Composable
private fun rememberOpenParts(isSearching: Boolean, sections: List<OverviewSection>): OpenParts {
    var changed by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var closedInSearch by rememberSaveable(isSearching) { mutableStateOf(emptyList<String>()) }
    val isOpen = { heading: ListHeading ->
        val name = keyOf(heading)
        if (isSearching) name !in closedInSearch else (name in changed) == (heading == ListHeading.Archived)
    }
    val toggle = { heading: ListHeading ->
        val name = keyOf(heading)
        if (isSearching) closedInSearch = closedInSearch.toggled(name) else changed = changed.toggled(name)
    }
    val setAll = { shouldOpen: Boolean ->
        sections.map { it.heading }.filter { isOpen(it) != shouldOpen }.forEach(toggle)
    }
    return OpenParts(isOpen, toggle, setAll)
}

private fun List<String>.toggled(name: String): List<String> = if (name in this) this - name else this + name

/** Two parts never share a key: a folder and the name of a group are the person's own text. */
private fun keyOf(heading: ListHeading): String = when (heading) {
    is ListHeading.State -> "state:${heading.section.name}"
    is ListHeading.Group -> "group:${heading.group.id}"
    is ListHeading.Folder -> "folder:${heading.path}"
    ListHeading.OpenOnComputer -> "open"
    is ListHeading.Project -> "project:${heading.project.computerId}:${heading.project.folder}"
    ListHeading.Archived -> "archived"
}

@Composable
private fun SectionHead(section: OverviewSection, title: String, open: OpenParts, menu: List<MenuEntry>) {
    val palette = FamiliarTheme.palette
    val muted = palette.surface.foregroundMuted
    val isOpen = open.isOpen(section.heading)
    val state = stringResource(if (isOpen) R.string.sessions_section_open else R.string.sessions_section_closed)
    val ground = Modifier.fillMaxWidth().background(palette.surface.sidebar.toColor())
    Row(ground, verticalAlignment = Alignment.CenterVertically) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clickable(role = Role.Button) { open.toggle(section.heading) }
                .heightIn(min = RowTokens.sectionHeader.toComposeDp())
                .padding(start = SpacingTokens.padding.toComposeDp())
                .semantics(mergeDescendants = true) {
                    heading()
                    stateDescription = state
                },
            horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s3.toComposeDp()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FamiliarIconImage(iconOf(section.heading), label = null, colour = muted)
            FamiliarText(title, Modifier.weight(1f, fill = false), TextRole.Section, maxLines = 1)
            FamiliarText(section.cards.size.toString(), Modifier, TextRole.Meta, muted)
            val arrow = if (isOpen) FamiliarIcon.KeyboardArrowDown else FamiliarIcon.ChevronRight
            FamiliarIconImage(arrow, label = null, colour = muted)
        }
        MenuButton(UiAction.MoreActions, stringResource(R.string.sessions_section_more, title), menu)
    }
}

private fun iconOf(heading: ListHeading): FamiliarIcon = when (heading) {
    is ListHeading.State -> when (heading.section) {
        SessionSection.NeedsYou -> FamiliarIcon.Notifications
        SessionSection.Working -> FamiliarIcon.Refresh
        SessionSection.Recent -> FamiliarIcon.History
    }

    is ListHeading.Group -> FamiliarIcon.Layers

    is ListHeading.Project -> if (heading.isCurrent) FamiliarIcon.FolderOpen else FamiliarIcon.Folder

    is ListHeading.Folder -> FamiliarIcon.Folder

    ListHeading.OpenOnComputer -> FamiliarIcon.Computer

    ListHeading.Archived -> FamiliarIcon.Archive
}

@Composable
private fun titleOf(heading: ListHeading, context: RowContext): String = when (heading) {
    is ListHeading.State -> stringResource(
        when (heading.section) {
            SessionSection.NeedsYou -> SystemR.string.section_needs_you
            SessionSection.Working -> SystemR.string.section_working
            SessionSection.Recent -> SystemR.string.section_recent
        },
    )

    is ListHeading.Group -> heading.group.name

    is ListHeading.Project ->
        context.nameOf(heading.project.computerId, heading.project.folder)
            ?: stringResource(R.string.sessions_section_no_folder)

    is ListHeading.Folder -> cleanName(heading.path).ifEmpty { stringResource(R.string.sessions_section_this_folder) }

    ListHeading.OpenOnComputer -> stringResource(R.string.sessions_section_open_on_computer)

    ListHeading.Archived -> stringResource(R.string.sessions_section_archived)
}

private class SectionTargets(
    val context: RowContext,
    val actions: SessionListActions,
    val onDialog: (ListDialog) -> Unit,
)

/** What can be done to every session of a part at once (SC-59); a search acts on single sessions only (US-142.2). */
@Composable
private fun sectionMenu(section: OverviewSection, open: OpenParts, targets: SectionTargets): List<MenuEntry> {
    val folding = listOf(
        MenuEntry(UiAction.ShowAll, stringResource(R.string.sessions_section_expand_all), { open.setAll(true) }),
        MenuEntry(UiAction.Close, stringResource(R.string.sessions_section_collapse_all), { open.setAll(false) }),
    )
    if (targets.context.search != null) return folding
    val group = (section.heading as? ListHeading.Group)?.group
    val ofGroup = group?.let { groupActions(it, targets.actions.onEvent) { next -> next?.let(targets.onDialog) } }
    val project = (section.heading as? ListHeading.Project)?.project?.takeIf { it.folder.isNotEmpty() }
    val ofProject = project?.let { projectEntries(it, targets.actions) }
    val ofDelete = listOfNotNull(deleteAllEntry(section.cards, targets.context, targets.actions))
    val ofAll = stopEntries(section, targets) + ofDelete
    return ofProject.orEmpty() + folding + ofGroup.orEmpty() + archiveEntry(section, targets) + ofAll
}

@Composable
private fun projectEntries(project: ProjectRef, actions: SessionListActions): List<MenuEntry> = listOf(
    MenuEntry(UiAction.Open, stringResource(R.string.sessions_project_open), { actions.onProject(project) }),
    MenuEntry(
        action = UiAction.NewSession,
        label = stringResource(R.string.sessions_section_new_session),
        onClick = { actions.onNewSessionIn(project) },
    ),
)

@Composable
private fun archiveEntry(section: OverviewSection, targets: SectionTargets): MenuEntry {
    val sessions = section.cards.map { it.entry.ref }
    val onEvent = targets.actions.onEvent
    return if (section.heading == ListHeading.Archived) {
        MenuEntry(
            action = UiAction.Unarchive,
            label = stringResource(R.string.sessions_section_unarchive_all),
            onClick = { onEvent(ListEvent.Unarchive(sessions)) },
        )
    } else {
        MenuEntry(
            action = UiAction.Archive,
            label = stringResource(R.string.sessions_section_archive_all),
            onClick = { onEvent(ListEvent.Archive(sessions)) },
        )
    }
}

/** Only while a session of the part runs on a computer that answers. */
@Composable
private fun stopEntries(section: OverviewSection, targets: SectionTargets): List<MenuEntry> {
    val running = section.cards.map { it.entry }
        .filter { isStoppable(it.row) && it.ref.computerId !in targets.context.offline }
    if (running.isEmpty()) return emptyList()
    return listOf(
        MenuEntry(
            action = UiAction.EndSession,
            label = stringResource(R.string.sessions_section_stop_all),
            onClick = { targets.actions.onEvent(ListEvent.Stop(running)) },
        ),
        MenuEntry(
            action = UiAction.EndSession,
            label = stringResource(R.string.sessions_section_kill_all),
            onClick = { targets.onDialog(ListDialog.Kill(running)) },
            weight = EntryWeight.Danger,
        ),
    )
}
