package com.vibeskoding.familiar.app.presentation.report

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import com.vibeskoding.familiar.core.report.Blackout
import com.vibeskoding.familiar.core.report.IssueReport
import com.vibeskoding.familiar.core.report.Problem
import com.vibeskoding.familiar.core.report.ReportFeature

/** A picture the person added, with the boxes that are painted over it before it leaves the app. */
@Immutable
data class ReportPicture(val id: Int, val image: ImageBitmap, val blackout: Blackout) {
    val fileName: String get() = "screenshot-$id.png"
}

/** How the whole text of a report reaches the issue page. */
enum class Paste {
    /** The link carries it. */
    None,

    /** It did not fit into the link and is on the clipboard. */
    FromClipboard,

    /** It did not fit into the link and the clipboard refused it, so the person saves it as a file. */
    FromFile,
}

/** The issue page was opened with [report]. */
@Immutable
data class SentReport(val report: IssueReport, val paste: Paste)

/** A file that the person saves through the system picker. */
sealed interface ReportFile {
    val name: String

    data class Text(override val name: String, val content: String) : ReportFile

    data class Picture(val picture: ReportPicture) : ReportFile {
        override val name: String get() = picture.fileName
    }
}

/** The last thing that did not work. */
enum class ReportFailure { NoBrowser, NotCopied, NotSaved, NotAPicture }

/** The report sheet (SC-81). */
@Immutable
data class ReportUi(
    /** What the phone recorded, newest first. */
    val problems: List<Problem>,
    /** The recorded problem the report is about; null for "None of these". */
    val picked: Problem?,
    /** What the report is about when no problem is picked. */
    val feature: ReportFeature,
    /** The name of the agent on the computer, for the names of the features. */
    val agent: String,
    val note: String,
    /** How many texts the person chose to hide. */
    val hiddenTexts: Int = 0,
    /** The report as it would be posted; null while the first one is written. */
    val report: IssueReport? = null,
    /** [report] is that of what is chosen and written now. */
    val isCurrent: Boolean = false,
    /** The person looked at this report and these pictures. */
    val isChecked: Boolean = false,
    val pictures: List<ReportPicture> = emptyList(),
    /** The picture that is open in the blackout editor. */
    val editing: ReportPicture? = null,
    val failure: ReportFailure? = null,
    /** The names of this phone could not be read, so no report is made and nothing can leave. */
    val isUnsafe: Boolean = false,
    /**
     * The texts of chats are at hand, so pasted chat from them is hidden. They are only those of the conversations
     * opened recently, so the preview still asks the person to look.
     */
    val knowsChat: Boolean = true,
    /** Not null once the issue page is open. */
    val sent: SentReport? = null,
)
