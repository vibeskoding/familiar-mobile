package com.vibeskoding.familiar.app.presentation.files

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vibeskoding.familiar.core.document.TextCodec
import com.vibeskoding.familiar.core.files.DetectedFile
import com.vibeskoding.familiar.core.files.FileFormat
import com.vibeskoding.familiar.core.files.FolderProblem
import com.vibeskoding.familiar.core.files.NodeKind
import com.vibeskoding.familiar.core.files.TextEncoding
import com.vibeskoding.familiar.core.files.detectFile
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.host.files.FileError
import com.vibeskoding.familiar.host.files.Located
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

/** Bytes of one page of the hex view; a multiple of every row width. */
internal const val HEX_PAGE_BYTES: Int = 4 * 1024

/** Pages kept for scrolling back; older ones are read again. It bounds the memory of a view over a huge file. */
private const val MAX_PAGES = 64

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
}

/** What the file screen works with, built by the wiring. */
class FileTools(
    val open: suspend () -> Outcome<OpenProject, FileError>,
    val activity: Flow<Unit>,
    val codec: TextCodec,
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
    private var reader: TextReader? = null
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

            FileEvent.LoadMore -> run { readOn(current.value.text.readBytes + PREVIEW_BYTES) }

            is FileEvent.Show -> current.update { it.copy(mode = event.mode) }

            is FileEvent.ViewAs -> run {
                val state = current.updateAndGet { it.viewedAs(event.format) }
                val unread = state.text.readBytes == 0L && !state.text.complete
                if (unread) state.detected?.encoding?.let { readText(it, PREVIEW_BYTES) }
            }

            is FileEvent.Decode -> run { readText(event.encoding, PREVIEW_BYTES) }

            is FileEvent.NeedPage -> viewModelScope.launch { readPage(event.number) }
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
        if (same) return current.update { it.copy(stale = false) }
        if (found.node.kind != NodeKind.File) {
            current.value = FileState(FilePhase.Unreadable, found.node, found.inProject)
            return
        }
        when (val head = files?.head(found) ?: Outcome.Failure(FileError.NotFound)) {
            is Outcome.Failure -> fail(head.error)
            is Outcome.Success -> showContent(found, detectFile(found.node.name, head.value))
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
            readText(chosen, maxOf(before.text.readBytes, PREVIEW_BYTES))
        }
    }

    /** Reads the text from its start. While a text is in view the new one replaces it only when it is as long. */
    private suspend fun readText(encoding: TextEncoding, until: Long) {
        val source = files ?: return
        val file = entry ?: return
        reader = TextReader(source, file, tools.codec, encoding, tools.compute)
        readOn(until)
    }

    private suspend fun readOn(until: Long) {
        val shown = current.value.text.readBytes
        reader?.readTo(until)?.collect { part ->
            when (part) {
                is Outcome.Failure -> fail(part.error)

                is Outcome.Success -> if (part.value.readBytes >= shown || part.value.complete) {
                    current.update { it.copy(text = part.value) }
                }
            }
        }
        val text = current.value.text
        val reached = line == null || text.complete || (text.lines.lastOrNull()?.number ?: 0) > line
        if (!reached && text.readBytes >= until) readOn(until + PREVIEW_BYTES)
    }

    private suspend fun readPage(number: Long) {
        val file = entry.takeIf { number !in current.value.pages } ?: return
        val bytes = files?.read(file, number * HEX_PAGE_BYTES, HEX_PAGE_BYTES)?.getOrNull() ?: return
        current.update { state ->
            val kept = if (state.pages.size < MAX_PAGES) state.pages else state.pages - state.pages.keys.first()
            state.copy(pages = kept + (number to bytes))
        }
    }
}
