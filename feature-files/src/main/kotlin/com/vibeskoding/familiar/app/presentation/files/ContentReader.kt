package com.vibeskoding.familiar.app.presentation.files

import com.vibeskoding.familiar.core.document.PixelSize
import com.vibeskoding.familiar.core.files.TextEncoding
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.files.FileError
import com.vibeskoding.familiar.host.files.PictureError
import com.vibeskoding.familiar.host.files.PictureSource
import com.vibeskoding.familiar.host.files.ProjectFiles
import com.vibeskoding.familiar.host.files.ReadableEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Bytes of one page of the hex view; a multiple of every row width. */
internal const val HEX_PAGE_BYTES: Int = 4 * 1024

/** Pages kept for scrolling back; older ones are read again. It bounds the memory of a view over a huge file. */
private const val MAX_PAGES = 64

/**
 * Reads the content of one version of a file into [state], as its view needs it: text from the start on, pages of
 * bytes, or a picture. [onFailure] hears of a read that failed.
 */
internal class ContentReader(
    private val files: ProjectFiles,
    private val entry: ReadableEntry,
    private val tools: FileTools,
    private val state: MutableStateFlow<FileState>,
    private val onFailure: (FileError) -> Unit,
) {
    private var reader: TextReader? = null

    /** Reads the text from its start. While a text is in view the new one replaces it only when it is as long. */
    suspend fun readText(encoding: TextEncoding, until: Long) {
        reader = TextReader(files, entry, tools.decoders.text, encoding, tools.compute)
        readOn(until)
    }

    /** Reads the text further, until [until] and at least past the line that a link asked for. */
    suspend fun readOn(until: Long) {
        val shown = state.value.text.readBytes
        reader?.readTo(until)?.collect { part ->
            when (part) {
                is Outcome.Failure -> onFailure(part.error)

                is Outcome.Success -> if (part.value.readBytes >= shown || part.value.complete) {
                    state.update { it.copy(text = part.value) }
                }
            }
        }
        val text = state.value.text
        val line = state.value.line
        val reached = line == null || text.complete || (text.lines.lastOrNull()?.number ?: 0) > line
        if (!reached && text.readBytes >= until) readOn(until + PREVIEW_BYTES)
    }

    suspend fun readPage(number: Long) {
        if (number in state.value.pages) return
        val bytes = files.read(entry, number * HEX_PAGE_BYTES, HEX_PAGE_BYTES).getOrNull() ?: return
        state.update { state ->
            val kept = if (state.pages.size < MAX_PAGES) state.pages else state.pages - state.pages.keys.first()
            state.copy(pages = kept + (number to bytes))
        }
    }

    /** Decodes the picture for a view of [box]. A picture that is already in view stays until the new one is there. */
    suspend fun readPicture(box: PixelSize) {
        val format = state.value.detected?.format ?: return
        val size = entry.node.size
        val source = PictureSource(format, size, files.windows(entry, 0L, size))
        when (val decoded = tools.decoders.pictures.decode(source, box)) {
            is Outcome.Success -> state.update { it.copy(picture = PictureView.Shown(decoded.value)) }

            is Outcome.Failure -> when (val error = decoded.error) {
                is PictureError.Unread -> onFailure(error.cause)
                is PictureError.Undecoded -> state.update { it.copy(picture = PictureView.Failed(error.problem)) }
            }
        }
    }
}
