package com.vibeskoding.familiar.app.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.presentation.settings.SectionUi
import com.vibeskoding.familiar.app.presentation.settings.SettingsFailure
import com.vibeskoding.familiar.app.presentation.settings.SettingsRow
import com.vibeskoding.familiar.app.presentation.settings.SettingsSection
import com.vibeskoding.familiar.app.presentation.settings.SettingsUi
import com.vibeskoding.familiar.app.settings.R
import com.vibeskoding.familiar.core.design.PaneTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.layout.WidthClass
import com.vibeskoding.familiar.ui.system.component.ActionRow
import com.vibeskoding.familiar.ui.system.component.AppBar
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.RowTexts
import com.vibeskoding.familiar.ui.system.component.currentWidthClass
import com.vibeskoding.familiar.ui.system.icons.ActionIcons
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.icons.UiAction
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/**
 * The settings (SC-39). On a narrow pane the categories are a page and each one opens its own; from the expanded
 * width, when this pane has room for both, the categories stay beside the open one. The open category survives a
 * rotation, a fold and the end of the process.
 */
@Composable
fun SettingsScreen(ui: SettingsUi, actions: SettingsActions, modifier: Modifier = Modifier) {
    var opened by rememberSaveable { mutableStateOf<SettingsSection?>(null) }
    var question by remember { mutableStateOf<Question?>(null) }
    val open = ui.sections.firstOrNull { it.section == opened }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val both = (PaneTokens.sidebar + PaneTokens.chatMinBesidePane).toComposeDp()
        val isSplit = currentWidthClass() >= WidthClass.Expanded && maxWidth >= both
        if (isSplit) {
            BesideEachOther(ui, open ?: ui.sections.firstOrNull(), actions, { opened = it }) { question = it }
        } else {
            BackHandler(enabled = open != null) { opened = null }
            OneAtATime(ui, open, actions, { opened = it }) { question = it }
        }
    }
    question?.let { asked -> QuestionDialog(asked, actions) { question = null } }
}

@Composable
private fun BesideEachOther(
    ui: SettingsUi,
    open: SectionUi?,
    actions: SettingsActions,
    onOpen: (SettingsSection?) -> Unit,
    ask: (Question) -> Unit,
) {
    Column {
        AppBar(stringResource(R.string.settings_title), onBack = actions.moves.back)
        Failure(ui.failure)
        Row {
            Categories(ui, open, onOpen, actions, Modifier.width(PaneTokens.sidebar.toComposeDp()))
            open?.let { Rows(it, actions, ask, Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun OneAtATime(
    ui: SettingsUi,
    open: SectionUi?,
    actions: SettingsActions,
    onOpen: (SettingsSection?) -> Unit,
    ask: (Question) -> Unit,
) {
    Column {
        val title = open?.let { textsOf(it.section).title } ?: R.string.settings_title
        AppBar(stringResource(title), onBack = { if (open == null) actions.moves.back() else onOpen(null) })
        Failure(ui.failure)
        if (open == null) {
            Categories(ui, chosen = null, onOpen, actions, Modifier.fillMaxWidth())
        } else {
            Rows(open, actions, ask, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun Categories(
    ui: SettingsUi,
    chosen: SectionUi?,
    onOpen: (SettingsSection) -> Unit,
    actions: SettingsActions,
    modifier: Modifier,
) {
    LazyColumn(modifier.fillMaxHeight()) {
        items(ui.sections, key = { it.section.name }) { item ->
            ActionRow(
                textsOf(item.section).toRow(),
                { onOpen(item.section) },
                selected = item.section == chosen?.section,
            )
        }
        if (ui.canReport) {
            item(key = "report") {
                val help = stringResource(R.string.settings_report_help)
                val texts = RowTexts(stringResource(R.string.settings_report), help, FamiliarIcon.BugReport)
                ActionRow(texts, actions.moves.report)
            }
        }
        item(key = "about") {
            val help = stringResource(R.string.settings_about_help)
            val icon = ActionIcons.of(UiAction.Details)
            ActionRow(RowTexts(stringResource(R.string.settings_about), help, icon), actions.moves.about)
        }
    }
}

@Composable
private fun Rows(section: SectionUi, actions: SettingsActions, ask: (Question) -> Unit, modifier: Modifier) {
    LazyColumn(modifier.fillMaxHeight()) {
        items(section.rows, key = ::keyOf) { SettingsRowView(it, actions, ask) }
    }
}

private fun keyOf(row: SettingsRow): String = when (row) {
    is SettingsRow.Switch -> "switch ${row.item.name}"
    is SettingsRow.Choice -> "choice ${row.item.name}"
    is SettingsRow.Slider -> "slider ${row.item.name}"
    is SettingsRow.Place -> "place ${row.item.name}"
    is SettingsRow.Updates -> "updates"
    is SettingsRow.Clear -> "clear ${row.computer?.id}"
}

/** Says that a change was not kept; the rows show the values that are. */
@Composable
private fun Failure(failure: SettingsFailure?) {
    val text = when (failure) {
        null -> return
        SettingsFailure.NotSaved -> R.string.settings_not_saved
        SettingsFailure.NotCleared -> R.string.settings_not_cleared
    }
    FamiliarText(
        text = stringResource(text),
        modifier = Modifier
            .padding(SpacingTokens.padding.toComposeDp())
            .semantics { liveRegion = LiveRegionMode.Assertive },
        colour = FamiliarTheme.palette.state.waitingText,
    )
}
