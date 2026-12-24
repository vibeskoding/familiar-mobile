package com.vibeskoding.familiar.app.ui.approvals

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.vibeskoding.familiar.app.approvals.R
import com.vibeskoding.familiar.app.presentation.approvals.CardUi
import com.vibeskoding.familiar.app.presentation.approvals.OutcomesUi
import com.vibeskoding.familiar.core.approval.ApprovalRequest
import com.vibeskoding.familiar.core.approval.RequestContent
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.component.ActionRow
import com.vibeskoding.familiar.ui.system.component.Chip
import com.vibeskoding.familiar.ui.system.component.ContentSheet
import com.vibeskoding.familiar.ui.system.component.FamiliarIconImage
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.RowTexts
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** What the popup can ask for: that the [shown] cards count as seen, and the whole input of one. */
internal class OutcomeActions(val onShown: (List<CardUi>) -> Unit, val onDetails: (CardUi) -> Unit)

/**
 * The Approvals button of the message box and its popup (DEC-194, SC-108): what became of the requests of a session,
 * newest first. The button is there only while the popup holds something, and counts what it has not shown yet.
 */
@Composable
internal fun ApprovalsButton(ui: OutcomesUi, actions: OutcomeActions, modifier: Modifier = Modifier) {
    if (!ui.isHeld) return
    var open by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(R.string.approvals_popup_title)
    val label =
        if (ui.unseen > 0) stringResource(R.string.approvals_popup_button_count, ui.unseen) else title
    val news = ui.closed.firstOrNull().takeIf { ui.unseen > 0 }?.let { outcomeLine(it) }.orEmpty()
    Chip(
        label = label,
        onClick = { open = true },
        modifier = modifier.semantics {
            liveRegion = LiveRegionMode.Polite
            stateDescription = news
        },
        icon = FamiliarIcon.History,
    )
    if (open) OutcomesSheet(title, ui, actions, onDismiss = { open = false })
}

@Composable
private fun OutcomesSheet(title: String, ui: OutcomesUi, actions: OutcomeActions, onDismiss: () -> Unit) {
    LaunchedEffect(ui.closed) { actions.onShown(ui.closed) }
    val inset = Modifier.padding(horizontal = SpacingTokens.padding.toComposeDp())
    ContentSheet(title, onDismiss) {
        // A request that waits is named before anything that says how seldom one does (DEC-226).
        if (ui.isWaiting) FamiliarText(stringResource(R.string.approvals_popup_waiting), inset)
        if (ui.isBypass) BypassNote(inset)
        LazyColumn {
            items(ui.closed, key = { it.request.decision.id }) { card ->
                OutcomeRow(card) {
                    onDismiss()
                    actions.onDetails(card)
                }
            }
        }
    }
}

/** A screen reader and a long press hear the whole sentence; no text says that the mode never asks. */
@Composable
private fun BypassNote(modifier: Modifier) {
    var whole by rememberSaveable { mutableStateOf(false) }
    val note = stringResource(R.string.approvals_popup_bypass)
    val detail = stringResource(R.string.approvals_popup_bypass_detail)
    Muted(
        note,
        modifier
            .pointerInput(Unit) { detectTapGestures(onLongPress = { whole = true }) }
            .semantics { contentDescription = "$note. $detail" },
    )
    if (whole) Muted(detail, modifier)
}

/** The outcome and the time first, then why it expired, then what was asked; a tap shows the whole input. */
@Composable
private fun OutcomeRow(card: CardUi, onDetails: () -> Unit) {
    val help = listOfNotNull(expiryText(card.state), subjectOf(card.request)).joinToString("\n")
    ActionRow(RowTexts(outcomeLine(card), help), onDetails) {
        FamiliarIconImage(FamiliarIcon.ChevronRight, stringResource(R.string.approvals_popup_details))
    }
}

/** What was asked for, never in the words of an open question (US-038.8). */
@Composable
internal fun subjectOf(request: ApprovalRequest): String = when (request.content) {
    is RequestContent.Questions -> stringResource(R.string.approvals_popup_question)

    is RequestContent.Edit,
    is RequestContent.NewContent,
    is RequestContent.Plan,
    is RequestContent.Tool,
    -> titleOf(request)
}
