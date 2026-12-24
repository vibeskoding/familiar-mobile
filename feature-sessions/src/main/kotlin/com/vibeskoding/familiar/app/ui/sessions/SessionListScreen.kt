package com.vibeskoding.familiar.app.ui.sessions

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import com.vibeskoding.familiar.app.presentation.sessions.SessionListUi
import com.vibeskoding.familiar.app.sessions.R
import com.vibeskoding.familiar.core.design.RowTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.session.OverviewSection
import com.vibeskoding.familiar.core.session.SessionSection
import com.vibeskoding.familiar.ui.system.component.AppBar
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarIconImage
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.IconAction
import com.vibeskoding.familiar.ui.system.component.MenuEntry
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.icons.UiAction
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp
import com.vibeskoding.familiar.ui.system.R as SystemR

/** Every session of every computer, "Needs you" first (US-017). The list is the only scroller of its pane. */
@Composable
internal fun SessionListScreen(
    ui: SessionListUi,
    commandName: String,
    actions: SessionListActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        AppBar(stringResource(R.string.sessions_title), more = moreActions(actions)) {
            if (ui.computerCount > 0) {
                IconAction(UiAction.NewSession, stringResource(R.string.new_session_title), actions.onNewSession)
            }
        }
        if (ui.notices.isNotEmpty()) ComputerNotices(ui.notices, commandName, actions)
        val sections = ui.sections
        when {
            ui.computerCount == 0 -> NoComputer(actions.onAddComputer)

            sections == null -> if (ui.notices.isEmpty()) Message(SystemR.string.loading_sessions)

            sections.isEmpty() -> NoSession(actions.onNewSession)

            else -> PullToRefresh(actions.onRefresh) {
                Sections(sections, RowContext(ui.nowMillis, showsComputer = ui.computerCount > 1), actions)
            }
        }
    }
}

@Composable
private fun moreActions(actions: SessionListActions): List<MenuEntry> = listOf(
    MenuEntry(UiAction.Refresh, stringResource(SystemR.string.refresh), actions.onRefresh),
    MenuEntry(UiAction.Computers, stringResource(SystemR.string.computers), actions.onComputers),
    MenuEntry(UiAction.Settings, stringResource(R.string.sessions_settings), actions.onSettings),
)

/** The first screen of a new phone: the one thing to do next is one tap away. */
@Composable
private fun NoComputer(onAdd: () -> Unit) =
    Message(R.string.sessions_no_computer_title, R.string.sessions_no_computer_body) {
        FamiliarButton(stringResource(SystemR.string.add_computer), onAdd, weight = ButtonWeight.Primary)
    }

@Composable
private fun NoSession(onStart: () -> Unit) =
    Message(SystemR.string.no_sessions_title, SystemR.string.no_sessions_body) {
        FamiliarButton(stringResource(R.string.sessions_start_one), onStart, weight = ButtonWeight.Primary)
    }

@Composable
private fun Message(title: Int, body: Int? = null, action: @Composable () -> Unit = {}) {
    Column(
        modifier = Modifier.fillMaxSize().padding(SpacingTokens.s6.toComposeDp()),
        verticalArrangement = Arrangement.spacedBy(SpacingTokens.block.toComposeDp(), Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        FamiliarText(stringResource(title), role = TextRole.Title)
        body?.let {
            FamiliarText(stringResource(it), colour = FamiliarTheme.palette.surface.foregroundMuted)
        }
        action()
    }
}

@Composable
private fun Sections(sections: List<OverviewSection>, context: RowContext, actions: SessionListActions) {
    var closed by rememberSaveable { mutableStateOf(emptyList<String>()) }
    LazyColumn(Modifier.fillMaxSize()) {
        sections.forEach { section ->
            val name = section.section.name
            val isOpen = name !in closed
            stickyHeader(key = name, contentType = "header") {
                SectionToggle(section, isOpen) { closed = if (isOpen) closed + name else closed - name }
            }
            if (isOpen) {
                items(
                    items = section.cards,
                    key = { "${it.entry.ref.computerId}/${it.entry.ref.sessionId.value}" },
                    contentType = { "session" },
                ) { card -> SessionListRow(card, context, actions) }
            }
        }
    }
}

@Composable
private fun SectionToggle(section: OverviewSection, isOpen: Boolean, onToggle: () -> Unit) {
    val palette = FamiliarTheme.palette
    val muted = palette.surface.foregroundMuted
    val (icon, title) = when (section.section) {
        SessionSection.NeedsYou -> FamiliarIcon.Notifications to SystemR.string.section_needs_you
        SessionSection.Working -> FamiliarIcon.Refresh to SystemR.string.section_working
        SessionSection.Recent -> FamiliarIcon.History to SystemR.string.section_recent
    }
    val state = stringResource(if (isOpen) R.string.sessions_section_open else R.string.sessions_section_closed)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.surface.sidebar.toColor())
            .clickable(role = Role.Button, onClick = onToggle)
            .heightIn(min = RowTokens.sectionHeader.toComposeDp())
            .padding(horizontal = SpacingTokens.s4.toComposeDp())
            .semantics(mergeDescendants = true) {
                heading()
                stateDescription = state
            },
        horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s3.toComposeDp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FamiliarIconImage(icon, label = null, colour = muted)
        FamiliarText(stringResource(title), role = TextRole.Section)
        FamiliarText(section.cards.size.toString(), Modifier.weight(1f), TextRole.Meta, muted)
        FamiliarIconImage(
            if (isOpen) FamiliarIcon.KeyboardArrowDown else FamiliarIcon.ChevronRight,
            null,
            colour = muted,
        )
    }
}
