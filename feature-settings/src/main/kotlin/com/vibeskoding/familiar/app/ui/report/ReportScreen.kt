package com.vibeskoding.familiar.app.ui.report

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.presentation.report.ReportUi
import com.vibeskoding.familiar.app.settings.R
import com.vibeskoding.familiar.ui.system.component.AppBar

/**
 * "Report a problem" (SC-81): what goes into a public issue, all of it visible before the person opens the page.
 * [blocksScreenshots] tells that screenshots of the app cannot be taken.
 */
@Composable
fun ReportScreen(ui: ReportUi, blocksScreenshots: Boolean, actions: ReportActions, modifier: Modifier = Modifier) {
    val editing = ui.editing
    if (editing != null) {
        BlackoutScreen(editing, actions.pictures, modifier)
        return
    }
    val save = rememberSaving(ui, actions.leave.save)
    val sent = ui.sent
    // Once the page is open, every way out ends the report.
    val leave = {
        if (sent != null) actions.leave.close()
        actions.back()
    }
    BackHandler(enabled = sent != null, onBack = leave)
    Column(modifier.fillMaxSize().imePadding()) {
        AppBar(stringResource(R.string.settings_report), onBack = leave)
        if (sent == null) {
            val add = rememberPictureAdding(actions.pictures.add)
            val preview = rememberPreview(ui.report)
            LazyColumn(Modifier.fillMaxSize()) {
                introduction()
                problems(ui, actions.draft)
                note(ui, actions.draft)
                preview(ui, preview, actions.draft)
                attachments(ui, AttachmentActions(add, save, actions), blocksScreenshots)
                ending(ui, save, actions)
            }
        } else {
            SentPage(ui, sent, save, actions)
        }
    }
}
