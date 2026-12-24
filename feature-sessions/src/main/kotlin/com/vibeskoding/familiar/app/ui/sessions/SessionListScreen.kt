package com.vibeskoding.familiar.app.ui.sessions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.presentation.sessions.ListControls
import com.vibeskoding.familiar.app.presentation.sessions.SessionListUi
import com.vibeskoding.familiar.app.sessions.R
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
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
    var dialog by remember { mutableStateOf<ListDialog?>(null) }
    Column(modifier.fillMaxSize()) {
        ListHeader(ui, actions) { dialog = it }
        if (ui.notices.isNotEmpty()) ComputerNotices(ui.notices, commandName, actions)
        ui.background.forEach { BackgroundCard(it, actions.onEvent) }
        val sections = ui.sections
        when {
            ui.computerCount == 0 -> NoComputer(actions.onAddComputer)
            sections == null -> if (ui.notices.isEmpty()) Message(SystemR.string.loading_sessions)
            sections.isEmpty() -> if (ui.controls.isNarrowed) NoMatch(ui.controls) else NoSession(actions.onNewSession)
            else -> PullToRefresh(actions.onRefresh) { SessionSections(ui, sections, actions) { dialog = it } }
        }
    }
    dialog?.let { ListDialogs(it, ui.controls, actions) { next -> dialog = next } }
}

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

/** The filters hide every session; an empty search says for what. */
@Composable
private fun NoMatch(controls: ListControls) {
    val query = controls.query?.trim().orEmpty()
    if (query.isEmpty()) {
        Message(R.string.sessions_organise_nothing_shown)
    } else {
        Message(stringResource(R.string.sessions_organise_no_match, query))
    }
}

@Composable
private fun Message(title: Int, body: Int? = null, action: @Composable () -> Unit = {}) =
    Message(stringResource(title), body?.let { stringResource(it) }, action)

@Composable
private fun Message(title: String, body: String? = null, action: @Composable () -> Unit = {}) {
    Column(
        modifier = Modifier.fillMaxSize().padding(SpacingTokens.s6.toComposeDp()),
        verticalArrangement = Arrangement.spacedBy(SpacingTokens.block.toComposeDp(), Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        FamiliarText(title, role = TextRole.Title)
        body?.let {
            FamiliarText(it, colour = FamiliarTheme.palette.surface.foregroundMuted)
        }
        action()
    }
}
