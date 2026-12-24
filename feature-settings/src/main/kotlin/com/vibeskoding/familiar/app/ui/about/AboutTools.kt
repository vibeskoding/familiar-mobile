package com.vibeskoding.familiar.app.ui.about

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.presentation.about.UsageUi
import com.vibeskoding.familiar.app.settings.R
import com.vibeskoding.familiar.core.report.Diagnostics
import com.vibeskoding.familiar.ui.system.component.ActionRow
import com.vibeskoding.familiar.ui.system.component.ConfirmDialog
import com.vibeskoding.familiar.ui.system.component.ConfirmTexts
import com.vibeskoding.familiar.ui.system.component.RowTexts
import com.vibeskoding.familiar.ui.system.component.SectionHeader
import com.vibeskoding.familiar.ui.system.icons.ActionIcons
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.icons.UiAction

private const val ARCHIVE_TYPE = "application/zip"

/** What Usage and Diagnostics show and do; [usage] is null until it is read. */
@Immutable
class AboutTools(
    val usage: UsageUi?,
    val exportFailed: Boolean,
    val reset: () -> Unit,
    val export: (name: String) -> Unit,
)

/** Opens "Save a copy" of the system and gives the chosen place to [save]. */
@Composable
internal fun rememberExport(save: (Uri) -> Unit): (name: String) -> Unit {
    val picker = rememberLauncherForActivityResult(CreateDocument(ARCHIVE_TYPE)) { it?.let(save) }
    return picker::launch
}

internal fun LazyListScope.usageAndDiagnostics(tools: AboutTools) {
    tools.usage?.let { usage ->
        item(key = R.string.settings_usage) { SectionHeader(stringResource(R.string.settings_usage)) }
        item(key = "usage") { Usage(usage, tools.reset) }
    }
    item(key = R.string.settings_diagnostics) { SectionHeader(stringResource(R.string.settings_diagnostics)) }
    item(key = "diagnostics") {
        Column {
            val texts = RowTexts(
                stringResource(R.string.settings_export),
                stringResource(R.string.settings_export_help),
                ActionIcons.of(UiAction.Details),
            )
            ActionRow(texts, { tools.export(Diagnostics.ARCHIVE_NAME) })
            if (tools.exportFailed) {
                Paragraph(
                    stringResource(R.string.settings_export_failed),
                    Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
                )
            }
        }
    }
}

@Composable
private fun Usage(usage: UsageUi, onReset: () -> Unit) {
    var isAsked by rememberSaveable { mutableStateOf(false) }
    Column {
        Paragraph(stringResource(R.string.settings_usage_week, usage.daysLastWeek))
        Paragraph(stringResource(R.string.settings_usage_days, usage.daysUsed))
        Paragraph(stringResource(R.string.settings_usage_crash_free, usage.crashFreeDays, usage.daysUsed))
        usage.messagesSent?.let { Paragraph(stringResource(R.string.settings_usage_messages, it)) }
        usage.cardsAnswered?.let { Paragraph(stringResource(R.string.settings_usage_cards, it)) }
        usage.sessionsOpened?.let { Paragraph(stringResource(R.string.settings_usage_sessions, it)) }
        val reset = RowTexts(
            stringResource(R.string.settings_usage_reset),
            stringResource(R.string.settings_usage_stays),
            FamiliarIcon.Delete,
        )
        ActionRow(reset, { isAsked = true })
    }
    if (isAsked) {
        ConfirmDialog(
            texts = ConfirmTexts(
                title = stringResource(R.string.settings_usage_reset_title),
                body = stringResource(R.string.settings_usage_reset_body),
                confirm = stringResource(R.string.settings_usage_reset),
            ),
            onConfirm = {
                isAsked = false
                onReset()
            },
            onCancel = { isAsked = false },
        )
    }
}
