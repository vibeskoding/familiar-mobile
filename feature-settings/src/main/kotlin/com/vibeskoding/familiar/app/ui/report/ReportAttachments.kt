package com.vibeskoding.familiar.app.ui.report

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.presentation.report.ReportPicture
import com.vibeskoding.familiar.app.presentation.report.ReportUi
import com.vibeskoding.familiar.app.settings.R
import com.vibeskoding.familiar.core.report.IssueReport
import com.vibeskoding.familiar.ui.system.component.ActionRow
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.RowTexts
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon

/** The files the person attaches by hand: the diagnostics and the blacked out pictures. */
internal fun LazyListScope.attachments(ui: ReportUi, actions: AttachmentActions, blocksScreenshots: Boolean) {
    header(R.string.settings_report_attachments)
    // The file is written from the report, so there is none while there is no report.
    if (ui.report != null) diagnostics(actions.save)
    items(ui.pictures, key = { "picture ${it.id}" }) { picture ->
        PictureRow(picture, actions.save)
        Buttons {
            FamiliarButton(
                stringResource(R.string.settings_report_black_out),
                { actions.report.pictures.edit(picture.id) },
                icon = FamiliarIcon.Edit,
            )
            FamiliarButton(
                stringResource(R.string.settings_report_remove),
                { actions.report.pictures.remove(picture.id) },
                icon = FamiliarIcon.Delete,
            )
        }
    }
    item(key = "add") {
        Buttons {
            FamiliarButton(stringResource(R.string.settings_report_add_picture), actions.add, icon = FamiliarIcon.Image)
        }
        Remark(stringResource(R.string.settings_report_pictures_warning))
        if (blocksScreenshots) {
            Remark(stringResource(R.string.settings_report_screenshots_blocked))
            Buttons {
                FamiliarButton(
                    stringResource(R.string.settings_report_screenshot_setting),
                    actions.report.screenshotSetting,
                )
            }
        }
    }
}

internal fun LazyListScope.diagnostics(save: (name: String) -> Unit) {
    item(key = "diagnostics") {
        val help = stringResource(R.string.settings_report_diagnostics_help)
        val texts = RowTexts(IssueReport.DIAGNOSTICS_FILE, help, FamiliarIcon.Save)
        ActionRow(texts, { save(IssueReport.DIAGNOSTICS_FILE) })
    }
}

@Composable
internal fun PictureRow(picture: ReportPicture, save: (name: String) -> Unit) {
    val help = stringResource(R.string.settings_report_picture_help)
    ActionRow(RowTexts(picture.fileName, help, FamiliarIcon.Image), { save(picture.fileName) })
}
