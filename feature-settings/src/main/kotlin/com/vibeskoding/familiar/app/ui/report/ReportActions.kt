package com.vibeskoding.familiar.app.ui.report

import android.net.Uri
import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.app.presentation.report.ReportFile
import com.vibeskoding.familiar.core.report.Blackout
import com.vibeskoding.familiar.core.report.IssueReport
import com.vibeskoding.familiar.core.report.Problem
import com.vibeskoding.familiar.core.report.ReportFeature

/** What the person chooses and writes. */
@Immutable
class DraftActions(
    val pick: (Problem) -> Unit,
    val pickNone: () -> Unit,
    val pickFeature: (ReportFeature) -> Unit,
    val write: (note: String) -> Unit,
    val hide: (text: String) -> Unit,
    val hideNothing: () -> Unit,
)

/** What happens to the pictures. */
@Immutable
class PictureActions(
    val add: (source: Uri) -> Unit,
    val edit: (id: Int?) -> Unit,
    val blackOut: (id: Int, Blackout) -> Unit,
    val remove: (id: Int) -> Unit,
)

/** How the report leaves the app. */
@Immutable
class LeaveActions(
    val check: (shown: IssueReport, isChecked: Boolean) -> Unit,
    val open: (IssueReport) -> Unit,
    val copyReport: (IssueReport) -> Unit,
    val copyLink: (IssueReport) -> Unit,
    val save: (target: Uri, ReportFile) -> Unit,
    /** Ends this report after the issue page was opened. */
    val close: () -> Unit,
)

@Immutable
class ReportActions(
    val back: () -> Unit,
    val draft: DraftActions,
    val pictures: PictureActions,
    val leave: LeaveActions,
    /** Opens the setting that blocks screenshots. */
    val screenshotSetting: () -> Unit,
)

/** What the attachments do: [add] opens the photo picker and [save] the file picker for the file of a name. */
internal class AttachmentActions(val add: () -> Unit, val save: (name: String) -> Unit, val report: ReportActions)
