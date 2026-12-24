package com.vibeskoding.familiar.app.ui.report

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.presentation.report.Paste
import com.vibeskoding.familiar.app.presentation.report.ReportFailure
import com.vibeskoding.familiar.app.presentation.report.ReportUi
import com.vibeskoding.familiar.app.presentation.report.SentReport
import com.vibeskoding.familiar.app.settings.R
import com.vibeskoding.familiar.core.report.IssueReport
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.CheckRow
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.RowTexts
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon

/** The tick and the ways out; the issue page opens only for a report that the person checked. */
internal fun LazyListScope.ending(ui: ReportUi, save: (name: String) -> Unit, actions: ReportActions) {
    val report = ui.report ?: return
    item(key = "checked") {
        CheckRow(
            texts = RowTexts(stringResource(R.string.settings_report_checked)),
            checked = ui.isChecked,
            onChange = { actions.leave.check(report, it) },
            enabled = ui.isCurrent,
        )
    }
    item(key = "leave") {
        Failure(ui.failure)
        Buttons {
            FamiliarButton(
                stringResource(R.string.settings_report_copy),
                { actions.leave.copyReport(report) },
                icon = FamiliarIcon.ContentCopy,
                enabled = ui.isCurrent,
            )
            FamiliarButton(
                stringResource(R.string.settings_report_save),
                { save(IssueReport.REPORT_FILE) },
                icon = FamiliarIcon.Save,
                enabled = ui.isCurrent,
            )
            if (ui.failure == ReportFailure.NoBrowser) {
                FamiliarButton(
                    stringResource(R.string.settings_report_copy_link),
                    { actions.leave.copyLink(report) },
                    icon = FamiliarIcon.ContentCopy,
                )
            }
            FamiliarButton(
                stringResource(R.string.settings_report_open),
                { actions.leave.open(report) },
                weight = ButtonWeight.Primary,
                icon = FamiliarIcon.OpenInNew,
                enabled = ui.isChecked,
            )
        }
    }
}

@Composable
private fun Failure(failure: ReportFailure?) {
    val text = when (failure) {
        null -> return
        ReportFailure.NoBrowser -> R.string.settings_report_no_browser
        ReportFailure.NotCopied -> R.string.settings_report_not_copied
        ReportFailure.NotSaved -> R.string.settings_report_not_saved
        ReportFailure.NotAPicture -> R.string.settings_report_not_a_picture
    }
    Paragraph(stringResource(text), Modifier.semantics { liveRegion = LiveRegionMode.Assertive })
}

/** What is left to do once the issue page is open. */
@Composable
internal fun SentPage(ui: ReportUi, sent: SentReport, save: (name: String) -> Unit, actions: ReportActions) {
    LazyColumn(Modifier.fillMaxSize()) {
        item(key = "opened") { Paragraph(stringResource(R.string.settings_report_opened)) }
        val paste = when (sent.paste) {
            Paste.None -> null
            Paste.FromClipboard -> R.string.settings_report_paste
            Paste.FromFile -> R.string.settings_report_paste_file
        }
        paste?.let { text -> item(key = "paste") { Paragraph(stringResource(text)) } }
        item(key = "steps") { Paragraph(stringResource(R.string.settings_report_steps)) }
        diagnostics(save)
        items(ui.pictures, key = { "picture ${it.id}" }) { PictureRow(it, save) }
        item(key = "end") {
            Failure(ui.failure)
            Buttons {
                FamiliarButton(
                    stringResource(R.string.settings_report_save),
                    { save(IssueReport.REPORT_FILE) },
                    icon = FamiliarIcon.Save,
                )
                FamiliarButton(
                    stringResource(R.string.settings_report_close),
                    {
                        actions.leave.close()
                        actions.back()
                    },
                    weight = ButtonWeight.Primary,
                )
            }
            Remark(stringResource(R.string.settings_report_added_text))
        }
    }
}
