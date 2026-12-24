package com.vibeskoding.familiar.app.ui.approvals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.approvals.R
import com.vibeskoding.familiar.app.presentation.approvals.CardUi
import com.vibeskoding.familiar.app.presentation.approvals.HistoryState
import com.vibeskoding.familiar.app.presentation.approvals.SessionDecisions
import com.vibeskoding.familiar.core.approval.PersonAnswer
import com.vibeskoding.familiar.core.approval.cardLine
import com.vibeskoding.familiar.core.approval.cardText
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.signing.hexOf
import com.vibeskoding.familiar.host.approval.ApprovalCard
import com.vibeskoding.familiar.host.records.ApprovalDecision
import com.vibeskoding.familiar.host.records.AuthMethod
import com.vibeskoding.familiar.host.records.LoggedApproval
import com.vibeskoding.familiar.ui.system.component.AppBar
import com.vibeskoding.familiar.ui.system.component.ConfirmDialog
import com.vibeskoding.familiar.ui.system.component.ConfirmTexts
import com.vibeskoding.familiar.ui.system.component.EntryWeight
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.MenuEntry
import com.vibeskoding.familiar.ui.system.icons.UiAction
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** The open cards of a session above its message box. With nothing to answer it takes no room at all. */
@Composable
internal fun SessionCards(
    decisions: SessionDecisions,
    onAnswer: (ApprovalCard, PersonAnswer) -> Unit,
    onOpenTerminal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (decisions.cards.isEmpty() && !decisions.terminalOnly) return
    Column(modifier.fillMaxWidth(), Arrangement.spacedBy(SpacingTokens.gapBlock.toComposeDp())) {
        // One card at a time: the next one shows when this one is answered, so no press can reach the wrong one.
        decisions.cards.firstOrNull()?.let { shown ->
            RequestCard(shown.card, shown.problem, CardActions({ onAnswer(shown.card, it) }, onOpenTerminal))
        }
        if (decisions.terminalOnly) TerminalOnly(onOpenTerminal)
    }
}

/** A request that has no card says so, and where it is answered (US-034.5). */
@Composable
private fun TerminalOnly(onOpenTerminal: () -> Unit) {
    Column(Modifier.padding(SpacingTokens.padding.toComposeDp())) {
        FamiliarText(stringResource(R.string.approvals_terminal_only))
        FamiliarButton(stringResource(R.string.approvals_open_terminal), onOpenTerminal)
    }
}

/** The full card of one request, for a notification and the "Needs you" list. */
@Composable
internal fun DecisionScreen(
    shown: CardUi?,
    onAnswer: (ApprovalCard, PersonAnswer) -> Unit,
    onOpenTerminal: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        val gone = stringResource(R.string.approvals_gone_title)
        AppBar(title = shown?.let { titleOf(it.card.request) } ?: gone, onBack = onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(SpacingTokens.padding.toComposeDp())) {
            if (shown == null) {
                FamiliarText(stringResource(R.string.approvals_gone_body))
            } else {
                RequestCard(shown.card, shown.problem, CardActions({ onAnswer(shown.card, it) }, onOpenTerminal))
            }
        }
    }
}

/** What the history screen can ask for. */
internal class HistoryActions(
    val onBack: () -> Unit,
    val onMore: () -> Unit,
    val onRetry: () -> Unit,
    val onDelete: () -> Unit,
    /** The local date and time with its offset. */
    val timeOf: (Long) -> String,
)

/** Every answer given from this phone (US-040); never the input, only its hash. */
@Composable
internal fun HistoryScreen(state: HistoryState, actions: HistoryActions, modifier: Modifier = Modifier) {
    var asking by rememberSaveable { mutableStateOf(false) }
    val filled = state is HistoryState.Loaded && state.entries.isNotEmpty()
    val delete = MenuEntry(
        action = UiAction.Delete,
        label = stringResource(R.string.approvals_history_delete),
        onClick = { asking = true },
        weight = EntryWeight.Danger,
    )
    Column(modifier.fillMaxSize()) {
        AppBar(
            title = stringResource(R.string.approvals_history_title),
            onBack = actions.onBack,
            more = if (filled) listOf(delete) else emptyList(),
        )
        when (state) {
            HistoryState.Loading -> Unit

            HistoryState.Failed -> Column(Modifier.padding(SpacingTokens.padding.toComposeDp())) {
                FamiliarText(stringResource(R.string.approvals_history_failed))
                FamiliarButton(stringResource(R.string.approvals_history_retry), actions.onRetry)
            }

            is HistoryState.Loaded -> HistoryList(state, actions)
        }
    }
    if (asking) {
        val name = stringResource(R.string.approvals_history_delete)
        ConfirmDialog(
            texts = ConfirmTexts(name, stringResource(R.string.approvals_history_delete_body), name),
            onConfirm = {
                asking = false
                actions.onDelete()
            },
            onCancel = { asking = false },
        )
    }
}

@Composable
private fun HistoryList(state: HistoryState.Loaded, actions: HistoryActions) {
    val padding = SpacingTokens.padding.toComposeDp()
    if (state.entries.isEmpty()) {
        Column(Modifier.padding(padding)) {
            FamiliarText(stringResource(R.string.approvals_history_empty), role = TextRole.Row)
            Muted(stringResource(R.string.approvals_history_empty_body))
        }
        return
    }
    LazyColumn(Modifier.fillMaxSize()) {
        items(state.entries, key = LoggedApproval::id) { Entry(it, actions.timeOf, Modifier.padding(padding)) }
        if (state.hasMore) {
            item {
                val more = stringResource(R.string.approvals_history_more)
                FamiliarButton(more, actions.onMore, Modifier.padding(horizontal = padding))
            }
        }
    }
}

/** Characters of a hash that tell two inputs apart at a glance. */
private const val HASH_CHARS = 12

@Composable
private fun Entry(logged: LoggedApproval, timeOf: (Long) -> String, modifier: Modifier) {
    val entry = logged.entry
    val outcome = entry.outcome
    val word = stringResource(wordOf(outcome.decision))
    val proof = stringResource(wordOf(outcome.authMethod))
    val hash = hexOf(entry.inputHash).take(HASH_CHARS)
    Column(modifier.fillMaxWidth()) {
        FamiliarText(
            stringResource(R.string.approvals_history_line, word, cardLine(entry.tool), timeOf(entry.decidedAtMs)),
            role = TextRole.Row,
        )
        Muted(stringResource(R.string.approvals_history_hash, hash, proof))
        outcome.denyReason?.let { FamiliarText(cardText(it).text) }
    }
}

private fun wordOf(decision: ApprovalDecision): Int = when (decision) {
    ApprovalDecision.Allowed -> R.string.approvals_history_allowed
    ApprovalDecision.Denied -> R.string.approvals_history_denied
    ApprovalDecision.Answered -> R.string.approvals_history_answered
}

private fun wordOf(method: AuthMethod): Int = when (method) {
    AuthMethod.Biometric -> R.string.approvals_auth_biometric
    AuthMethod.DeviceCredential -> R.string.approvals_auth_screen_lock
    AuthMethod.None -> R.string.approvals_auth_none
}
