package com.vibeskoding.familiar.app.ui.approvals

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.approvals.R
import com.vibeskoding.familiar.app.presentation.approvals.CardUi
import com.vibeskoding.familiar.app.presentation.approvals.wholeInput
import com.vibeskoding.familiar.core.approval.ApprovalRequest
import com.vibeskoding.familiar.core.approval.RequestContent
import com.vibeskoding.familiar.core.approval.cardLine
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.MoreActions
import com.vibeskoding.familiar.ui.system.theme.TextRole

/**
 * A closed request: what became of it first, then what was asked, complete. Nothing on it looks like an answer
 * (US-038.8).
 */
@Composable
internal fun ColumnScope.ClosedBody(card: CardUi) {
    val request = card.request
    val content = request.content
    Row(verticalAlignment = Alignment.CenterVertically) {
        val announced = Modifier.weight(1f).semantics {
            heading()
            liveRegion = LiveRegionMode.Polite
        }
        FamiliarText(outcomeLine(card), announced, TextRole.Row)
        MoreActions(if (content is RequestContent.Plan) listOf(copyOf(content)) else emptyList())
    }
    expiryText(card.state)?.let { FamiliarText(it) }
    Muted(subjectOf(request))
    OriginLines(request)
    InputReader(remember(request) { wholeInput(request) }, onReadToEnd = {})
}

@Composable
internal fun OriginLines(request: ApprovalRequest) {
    request.origin.agent?.let { Muted(stringResource(R.string.approvals_from_agent, cardLine(it))) }
    request.origin.folder?.let { Muted(stringResource(R.string.approvals_folder, cardLine(it))) }
}
