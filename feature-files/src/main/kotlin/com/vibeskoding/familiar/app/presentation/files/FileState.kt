package com.vibeskoding.familiar.app.presentation.files

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.core.document.Picture
import com.vibeskoding.familiar.core.document.PictureProblem
import com.vibeskoding.familiar.core.document.TextLines
import com.vibeskoding.familiar.core.files.Confidence
import com.vibeskoding.familiar.core.files.DetectedFile
import com.vibeskoding.familiar.core.files.FileFamily
import com.vibeskoding.familiar.core.files.FileFormat
import com.vibeskoding.familiar.core.files.FileNode
import com.vibeskoding.familiar.core.files.FolderProblem
import com.vibeskoding.familiar.core.files.TextEncoding

/** The ways to look at one file; the bar offers two at most. */
enum class ViewMode { Preview, Source, Bytes }

/** The views of a format, the first one is shown first. */
internal val FileFormat.modes: List<ViewMode>
    get() = when (family) {
        FileFamily.Markdown -> listOf(ViewMode.Preview, ViewMode.Source)

        FileFamily.Diff -> listOf(ViewMode.Preview, ViewMode.Source)

        FileFamily.Empty,
        FileFamily.Text,
        FileFamily.Html,
        FileFamily.Table,
        FileFamily.Structured,
        FileFamily.Notebook,
        FileFamily.Diagram,
        -> listOf(ViewMode.Source)

        FileFamily.Image -> listOf(ViewMode.Preview, ViewMode.Bytes)

        FileFamily.Pdf,
        FileFamily.Archive,
        FileFamily.Audio,
        FileFamily.Video,
        FileFamily.Executable,
        FileFamily.Font,
        FileFamily.Database,
        FileFamily.Binary,
        -> listOf(ViewMode.Bytes)
    }

/** The view a file opens in; a link to a [line] needs the one that has lines. */
internal fun FileFormat.firstMode(line: Int?): ViewMode =
    ViewMode.Source.takeIf { line != null && it in modes } ?: modes.first()

/** Largest file that is drawn as a preview or coloured: both need the whole text at once. */
internal const val PREVIEW_BYTES: Long = 1024L * 1024

/** The part of a text that is on the phone. [readBytes] counts from the start of the file. */
data class ReadText(
    val lines: TextLines = TextLines.empty,
    val encoding: TextEncoding = TextEncoding.Utf8,
    val readBytes: Long = 0L,
    val complete: Boolean = false,
)

/** Where the screen stands with a picture. */
sealed interface PictureView {
    data object Loading : PictureView

    data class Shown(val picture: Picture) : PictureView

    data class Failed(val problem: PictureProblem) : PictureView
}

/** Where the screen stands with its file. */
sealed interface FilePhase {
    data object Loading : FilePhase

    data class Problem(val problem: FolderProblem) : FilePhase

    /** A secret; nothing of it was read. */
    data object Refused : FilePhase

    /** The path leads out of the project, to [target]. */
    data class Outside(val target: String) : FilePhase

    /** A pipe, a socket or a device: only its facts are shown. */
    data object Unreadable : FilePhase

    data object Open : FilePhase
}

/** Everything the file screen shows. [pages] are the bytes that the hex view has, by the number of their page. */
@Immutable
data class FileState(
    val phase: FilePhase = FilePhase.Loading,
    val node: FileNode? = null,
    val inProject: Boolean = true,
    val detected: DetectedFile? = null,
    val mode: ViewMode = ViewMode.Source,
    val text: ReadText = ReadText(),
    val pages: Map<Long, ByteArray> = emptyMap(),
    val picture: PictureView = PictureView.Loading,
    /** The line a link asked for; the source scrolls to it once. */
    val line: Int? = null,
    val copy: CopyState = CopyState.None,
    /** The connection is gone; what is shown may be old. */
    val stale: Boolean = false,
) {
    /** The content of the open file is text. */
    val isText: Boolean get() = phase == FilePhase.Open && detected?.encoding != null

    /** A preview needs the whole file and a size it can draw. */
    val canPreview: Boolean get() = text.complete && (node?.size ?: 0L) <= PREVIEW_BYTES

    /** The same file with another viewer. Bytes that are no text show as ISO-8859-1: every byte is a character. */
    internal fun viewedAs(format: FileFormat): FileState {
        val encoding = detected?.encoding ?: TextEncoding.Latin1.takeIf { ViewMode.Bytes !in format.modes }
        return copy(detected = DetectedFile(format, Confidence.Name, encoding), mode = format.modes.first())
    }
}
