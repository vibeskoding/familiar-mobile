package com.vibeskoding.familiar.app.ui.report

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.vibeskoding.familiar.app.presentation.report.ReportFile
import com.vibeskoding.familiar.app.presentation.report.ReportUi
import com.vibeskoding.familiar.core.report.IssueReport

private const val MARKDOWN = "text/markdown"
private const val PNG = "image/png"

/** The files that [ui] offers, by their names. */
private fun fileNamed(name: String, ui: ReportUi): ReportFile? {
    val report = ui.sent?.report ?: ui.report
    return when (name) {
        IssueReport.REPORT_FILE -> report?.let { ReportFile.Text(name, it.file) }
        IssueReport.DIAGNOSTICS_FILE -> report?.let { ReportFile.Text(name, it.diagnosticsFile(ui.problems)) }
        else -> ui.pictures.firstOrNull { it.fileName == name }?.let(ReportFile::Picture)
    }
}

/**
 * Asks where to save the file of a name and gives it to [save]. Only the name is remembered while the picker is open,
 * so a rotation or the end of the process loses nothing.
 */
@Composable
internal fun rememberSaving(ui: ReportUi, save: (Uri, ReportFile) -> Unit): (name: String) -> Unit {
    var wanted by rememberSaveable { mutableStateOf<String?>(null) }
    val shown by rememberUpdatedState(ui)
    val answer = { target: Uri? ->
        val file = wanted?.let { fileNamed(it, shown) }
        if (target != null && file != null) save(target, file)
        wanted = null
    }
    val markdown = rememberLauncherForActivityResult(CreateDocument(MARKDOWN), answer)
    val png = rememberLauncherForActivityResult(CreateDocument(PNG), answer)
    return { name ->
        wanted = name
        val picker = if (name.endsWith(".png")) png else markdown
        picker.launch(name)
    }
}

/** Opens the system's photo picker, which needs no permission, and gives the chosen picture to [add]. */
@Composable
internal fun rememberPictureAdding(add: (Uri) -> Unit): () -> Unit {
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { chosen -> chosen?.let(add) }
    return { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }
}
