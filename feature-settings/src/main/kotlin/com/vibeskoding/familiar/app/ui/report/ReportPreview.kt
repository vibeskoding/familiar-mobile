package com.vibeskoding.familiar.app.ui.report

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.presentation.report.ReportUi
import com.vibeskoding.familiar.app.settings.R
import com.vibeskoding.familiar.core.report.IssueReport
import com.vibeskoding.familiar.ui.system.component.ErrorLine
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FieldTexts
import com.vibeskoding.familiar.ui.system.component.LabelledField
import com.vibeskoding.familiar.ui.system.component.ReadingArea

/** The fields that show the report, and the one for a text to hide, which a selection in them fills. */
internal class ReportPreview(val title: TextFieldState, val body: TextFieldState, val hide: TextFieldState)

@Composable
internal fun rememberPreview(report: IssueReport?): ReportPreview {
    val title = remember(report?.title) { TextFieldState(report?.title.orEmpty()) }
    val body = remember(report?.body) { TextFieldState(report?.body.orEmpty()) }
    val hide = remember { TextFieldState() }
    FillFromSelection(title, hide)
    FillFromSelection(body, hide)
    return remember(title, body, hide) { ReportPreview(title, body, hide) }
}

@Composable
private fun FillFromSelection(from: TextFieldState, into: TextFieldState) {
    LaunchedEffect(from, into) {
        snapshotFlow { from.selection }.collect { chosen ->
            if (!chosen.collapsed) into.setTextAndPlaceCursorAtEnd(from.text.substring(chosen.min, chosen.max))
        }
    }
}

/** The title and body as they will be posted, what was hidden, and a way to hide more. */
internal fun LazyListScope.preview(ui: ReportUi, shown: ReportPreview, actions: DraftActions) {
    header(R.string.settings_report_preview)
    if (ui.isUnsafe) {
        item(key = "unsafe") { ErrorLine(stringResource(R.string.settings_report_unsafe), Modifier.inset()) }
        return
    }
    // Never all chats are at hand, so the person is told to look in every case (US-212.2).
    val chat = if (ui.knowsChat) R.string.settings_report_chat_partial else R.string.settings_report_chat_unknown
    item(key = "chat") { Remark(stringResource(chat)) }
    val report = ui.report
    if (report == null) {
        item(key = "writing") { Remark(stringResource(R.string.settings_report_writing)) }
        return
    }
    item(key = "title") {
        val texts = FieldTexts(stringResource(R.string.settings_report_title_label))
        ReadingArea(shown.title, texts, chipsOf(report.title), Modifier.inset())
    }
    item(key = "body") {
        val texts = FieldTexts(stringResource(R.string.settings_report_body_label))
        ReadingArea(shown.body, texts, chipsOf(report.body), Modifier.inset())
    }
    item(key = "hidden") {
        Remark(hiddenSummary(report.hidden), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
    item(key = "hide") { HideField(shown.hide, ui.hiddenTexts, actions) }
}

@Composable
private fun HideField(state: TextFieldState, hiddenTexts: Int, actions: DraftActions) {
    val hide = {
        actions.hide(state.text.toString())
        state.setTextAndPlaceCursorAtEnd("")
    }
    val texts = FieldTexts(
        stringResource(R.string.settings_report_hide_label),
        stringResource(R.string.settings_report_hide_hint),
    )
    LabelledField(state, texts, Modifier.inset(), onSubmit = hide)
    Buttons {
        FamiliarButton(stringResource(R.string.settings_report_hide), hide, enabled = state.text.isNotBlank())
        if (hiddenTexts > 0) {
            FamiliarButton(stringResource(R.string.settings_report_unhide), actions.hideNothing)
        }
    }
    if (hiddenTexts > 0) {
        Remark(pluralStringResource(R.plurals.settings_report_own_hidden, hiddenTexts, hiddenTexts))
    }
}
