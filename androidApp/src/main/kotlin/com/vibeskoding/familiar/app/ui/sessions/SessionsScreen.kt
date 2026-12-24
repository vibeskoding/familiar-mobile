package com.vibeskoding.familiar.app.ui.sessions

import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.R
import com.vibeskoding.familiar.app.presentation.sessions.ConnectionUi
import com.vibeskoding.familiar.app.presentation.sessions.ListProblem
import com.vibeskoding.familiar.app.presentation.sessions.RetryReason
import com.vibeskoding.familiar.app.presentation.sessions.SessionsUi
import com.vibeskoding.familiar.core.design.BarTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.session.BoardSection
import com.vibeskoding.familiar.core.session.SessionSection
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarIconImage
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.IconAction
import com.vibeskoding.familiar.ui.system.component.PaneBar
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.icons.UiAction
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp
import java.util.Date

/** The bar above the sessions: which computer, how its connection is, Refresh and Computers. */
@Composable
fun SessionsBar(ui: SessionsUi, onRefresh: () -> Unit, onComputers: () -> Unit) {
    PaneBar(Modifier.padding(start = SpacingTokens.s4.toComposeDp())) {
        Column(Modifier.weight(1f)) {
            FamiliarText(ui.computer.label, Modifier.semantics { heading() }, TextRole.Row, maxLines = 1)
            FamiliarText(
                text = connectionText(ui.connection),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                role = TextRole.Meta,
                colour = FamiliarTheme.palette.surface.foregroundMuted,
                maxLines = 1,
            )
        }
        IconAction(UiAction.Refresh, stringResource(R.string.refresh), onRefresh)
        IconAction(UiAction.Computers, stringResource(R.string.computers), onComputers)
    }
}

@Composable
private fun connectionText(connection: ConnectionUi): String = when (connection) {
    ConnectionUi.Connecting -> stringResource(R.string.state_connecting)
    ConnectionUi.Online -> stringResource(R.string.state_online)
    is ConnectionUi.Retrying -> stringResource(R.string.state_retrying, connection.failures)
    ConnectionUi.Stopped -> stringResource(R.string.state_stopped)
}

/** The sessions of one computer, "Needs you" first (US-017), read-only. [commandName] is the agent's command. */
@Composable
fun SessionsScreen(ui: SessionsUi, commandName: String, onRefresh: () -> Unit, modifier: Modifier = Modifier) {
    val sections = ui.sections
    Column(modifier.fillMaxSize()) {
        Notice(ui, commandName, onRefresh)
        when {
            sections == null -> if (ui.problem == null && ui.connection !is ConnectionUi.Retrying) Loading()
            sections.isEmpty() -> NoSessions()
            else -> SessionList(sections, ui.readAtMillis ?: 0L)
        }
    }
}

/** What is wrong, how old the list is, and Retry; nothing while all is well. */
@Composable
private fun Notice(ui: SessionsUi, commandName: String, onRefresh: () -> Unit) {
    val text = ui.problem?.let { problemText(it, commandName) }
        ?: (ui.connection as? ConnectionUi.Retrying)?.let { stringResource(reasonText(it.reason)) }
        ?: return
    val palette = FamiliarTheme.palette
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.surface.surfaceVariant.toColor())
            .padding(SpacingTokens.s4.toComposeDp(), SpacingTokens.s2.toComposeDp()),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s2.toComposeDp())) {
            FamiliarIconImage(FamiliarIcon.Warning, label = null, colour = palette.accent.warning)
            FamiliarText(text, Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite })
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FamiliarText(ui.readAtMillis?.let { updatedText(it) }.orEmpty(), role = TextRole.Meta)
            FamiliarButton(stringResource(R.string.retry_now), onRefresh)
        }
    }
}

/** The clock time in the user's own 12 or 24 hour format and time zone. */
@Composable
private fun updatedText(readAtMillis: Long): String =
    stringResource(R.string.updated_at, DateFormat.getTimeFormat(LocalContext.current).format(Date(readAtMillis)))

@StringRes
private fun reasonText(reason: RetryReason): Int = when (reason) {
    RetryReason.UnknownName -> R.string.reason_unknown_name
    RetryReason.Refused -> R.string.reason_refused
    RetryReason.TimedOut -> R.string.reason_timed_out
    RetryReason.NoRoute -> R.string.reason_no_route
    RetryReason.NotSsh -> R.string.reason_not_ssh
    RetryReason.Interrupted -> R.string.reason_interrupted
}

@Composable
private fun problemText(problem: ListProblem, commandName: String): String = when (problem) {
    ListProblem.NoCommand -> stringResource(R.string.problem_no_command, commandName)

    is ListProblem.CommandFailed ->
        stringResource(R.string.problem_command_failed, commandName, problem.exitCode, problem.message)

    ListProblem.NotAList -> stringResource(R.string.problem_not_a_list, commandName)

    ListProblem.TooSlow -> stringResource(R.string.problem_too_slow)
}

@Composable
private fun Loading() = Centred {
    FamiliarText(
        text = stringResource(R.string.loading_sessions),
        colour = FamiliarTheme.palette.surface.foregroundMuted,
    )
}

@Composable
private fun NoSessions() = Centred {
    FamiliarText(stringResource(R.string.no_sessions_title), role = TextRole.Title)
    FamiliarText(
        text = stringResource(R.string.no_sessions_body),
        colour = FamiliarTheme.palette.surface.foregroundMuted,
    )
}

@Composable
private fun Centred(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().padding(SpacingTokens.s6.toComposeDp()), Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) { content() }
    }
}

/** [nowMillis] is the time of the last read, so ages move with the list and stand still while it is old. */
@Composable
private fun SessionList(sections: List<BoardSection>, nowMillis: Long) {
    LazyColumn(Modifier.fillMaxSize()) {
        sections.forEach { section ->
            stickyHeader(key = section.section.name, contentType = "header") { SectionHeader(section) }
            items(section.cards, key = { it.key }, contentType = { "session" }) { card ->
                SessionRowView(card, nowMillis)
            }
        }
    }
}

@Composable
private fun SectionHeader(section: BoardSection) {
    val palette = FamiliarTheme.palette
    val (icon, title) = when (section.section) {
        SessionSection.NeedsYou -> FamiliarIcon.Notifications to R.string.section_needs_you
        SessionSection.Working -> FamiliarIcon.Refresh to R.string.section_working
        SessionSection.Recent -> FamiliarIcon.History to R.string.section_recent
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.surface.sidebar.toColor())
            .heightIn(min = BarTokens.subBar.toComposeDp())
            .padding(horizontal = SpacingTokens.s4.toComposeDp())
            .semantics(mergeDescendants = true) { heading() },
        horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s3.toComposeDp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FamiliarIconImage(icon, label = null, colour = palette.surface.foregroundMuted)
        FamiliarText(stringResource(title), role = TextRole.Section)
        FamiliarText(section.cards.size.toString(), role = TextRole.Meta, colour = palette.surface.foregroundMuted)
    }
}
