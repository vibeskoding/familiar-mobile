package com.vibeskoding.familiar.app.presentation.files

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vibeskoding.familiar.core.document.PixelSize
import com.vibeskoding.familiar.core.document.TextCodec
import com.vibeskoding.familiar.core.files.DetectedFile
import com.vibeskoding.familiar.core.files.FileFamily
import com.vibeskoding.familiar.core.files.FileFormat
import com.vibeskoding.familiar.core.files.FolderProblem
import com.vibeskoding.familiar.core.files.NodeKind
import com.vibeskoding.familiar.core.files.TextEncoding
import com.vibeskoding.familiar.core.files.detectFile
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.host.files.FileError
import com.vibeskoding.familiar.host.files.Located
import com.vibeskoding.familiar.host.files.PhoneCopies
import com.vibeskoding.familiar.host.files.PictureDecoder
import com.vibeskoding.familiar.host.files.ProjectFiles
import com.vibeskoding.familiar.host.files.ReadableEntry
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch

/** What the person did on the file screen. */
sealed interface FileEvent {
    data object Refresh : FileEvent

    /** Yes to the question about a path outside the project. */
    data object OpenOutside : FileEvent

    data object LoadMore : FileEvent

    data class Show(val mode: ViewMode) : FileEvent

    data class ViewAs(val format: FileFormat) : FileEvent

    data class Decode(val encoding: TextEncoding) : FileEvent

    /** The hex view needs the page [number]. */
    data class NeedPage(val number: Long) : FileEvent

    /** The place for a picture is [box] large; it changes with the window. */
    data class Fit(val box: PixelSize) : FileEvent

    /** The person picked [place] on the phone for a copy. */
    data class SaveCopy(val place: String) : FileEvent

    /** Stop the copy, or close the message about it. */
    data object DismissCopy : FileEvent
}

/** What turns bytes into something to look at. */
class Decoders(val text: TextCodec, val pictures: PictureDecoder)

/** What the file screen works with, built by the wiring. */
class FileTools(
    val open: suspend () -> Outcome<OpenProject, FileError>,
    val activity: Flow<Unit>,
    val decoders: Decoders,
    val copies: PhoneCopies,
    val compute: CoroutineDispatcher,
    val consents: Consents,
)

/**
 * State holder of one file, [path], read-only. [line] is the line a link asked for: the text is read at least that
 * far. The file is read again when its size or time changes on the computer.
 */
class FileModel(private val path: String, private val line: Int?, private val tools: FileTools) : ViewModel() {
    private val current = MutableStateFlow(FileState(line = line))
    val state: StateFlow<FileState> = current.asStateFlow()

    private var files: ProjectFiles? = null
    private var entry: ReadableEntry? = null
    private var question: Located.Outside? = null
    private var content: ContentReader? = null

    /** The place for a picture; null until the screen has measured it. */
    private var box: PixelSize? = null
    private val copier = FileCopier(tools.copies, viewModelScope, current)
    private var loading: Job? = null

    init {
        load()
    }

    suspend fun keepFresh(): Unit = refreshAlong(tools.activity, ::load)

    fun onEvent(event: FileEvent) {
        when (event) {
            FileEvent.Refresh -> load()

            FileEvent.OpenOutside -> question?.let {
                tools.consents.agree(it.target)
                run { show(it.agreed()) }
            }

            FileEvent.LoadMore -> run { content?.readOn(current.value.text.readBytes + PREVIEW_BYTES) }

            is FileEvent.Show -> current.update { it.copy(mode = event.mode) }

            is FileEvent.ViewAs -> run {
                val state = current.updateAndGet { it.viewedAs(event.format) }
                val unread = state.text.readBytes == 0L && !state.text.complete
                if (unread) state.detected?.encoding?.let { content?.readText(it, PREVIEW_BYTES) }
            }

            is FileEvent.Decode -> run { content?.readText(event.encoding, PREVIEW_BYTES) }

            is FileEvent.NeedPage -> viewModelScope.launch { content?.readPage(event.number) }

            is FileEvent.Fit -> if (event.box != box) {
                box = event.box
                run { readPicture() }
            }

            is FileEvent.SaveCopy -> files?.let { source -> entry?.let { copier.start(source, it, event.place) } }

            FileEvent.DismissCopy -> copier.dismiss()
        }
    }

    /** One read of the text at a time; a refresh waits for its next turn, a wish of the person comes first. */
    private fun run(work: suspend () -> Unit) {
        loading?.cancel()
        loading = viewModelScope.launch { work() }
    }

    private fun load() {
        if (loading?.isActive != true) loading = viewModelScope.launch { locate() }
    }

    private suspend fun locate() {
        val opened = files?.let { Outcome.Success(it) } ?: tools.open().map { it.files.also { found -> files = found } }
        when (val located = opened.flatMap { it.locate(path) }) {
            is Outcome.Failure -> fail(located.error)

            is Outcome.Success -> when (val found = located.value) {
                Located.Refused -> current.value = FileState(FilePhase.Refused)

                is Located.Readable -> show(found.entry)

                is Located.Outside -> if (tools.consents.covers(found.target)) {
                    show(found.agreed())
                } else {
                    question = found
                    current.value = FileState(FilePhase.Outside(found.target))
                }
            }
        }
    }

    /** What is on the screen stays when only the connection is gone. */
    private fun fail(error: FileError) {
        val problem = error.toProblem()
        if (problem == FolderProblem.NotConnected) files = null
        current.update {
            val keeps = problem == FolderProblem.NotConnected && it.phase == FilePhase.Open
            if (keeps) it.copy(stale = true) else it.copy(phase = FilePhase.Problem(problem))
        }
    }

    private suspend fun show(found: ReadableEntry) {
        val same = found.node == entry?.node && current.value.phase == FilePhase.Open
        entry = found
        when {
            same -> current.update { it.copy(stale = false) }
            found.node.kind == NodeKind.File -> files?.let { open(it, found) }
            else -> current.value = FileState(FilePhase.Unreadable, found.node, found.inProject)
        }
    }

    private suspend fun open(source: ProjectFiles, found: ReadableEntry) {
        when (val head = source.head(found)) {
            is Outcome.Failure -> fail(head.error)

            is Outcome.Success -> {
                content = ContentReader(source, found, tools, current, ::fail)
                showContent(found, detectFile(found.node.name, head.value))
            }
        }
    }

    /** A choice the person made about the view survives a change of the file. */
    private suspend fun showContent(found: ReadableEntry, detected: DetectedFile) {
        val before = current.value
        val first = before.phase != FilePhase.Open
        val format = if (first) detected else before.detected ?: detected
        current.update {
            it.copy(
                phase = FilePhase.Open,
                node = found.node,
                inProject = found.inProject,
                detected = format,
                mode = if (first) format.format.firstMode(line) else it.mode,
                pages = emptyMap(),
                stale = false,
            )
        }
        format.encoding?.let { encoding ->
            val chosen = if (first) encoding else before.text.encoding
            content?.readText(chosen, maxOf(before.text.readBytes, PREVIEW_BYTES))
        }
        readPicture()
    }

    private suspend fun readPicture() {
        val isPicture = current.value.detected?.format?.family == FileFamily.Image
        if (isPicture) box?.let { content?.readPicture(it) }
    }
}
