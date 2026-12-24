package com.vibeskoding.familiar.app.presentation.files

import com.vibeskoding.familiar.core.document.LineCutter
import com.vibeskoding.familiar.core.document.TextCodec
import com.vibeskoding.familiar.core.files.TextEncoding
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.files.FileError
import com.vibeskoding.familiar.host.files.ProjectFiles
import com.vibeskoding.familiar.host.files.ReadableEntry
import com.vibeskoding.familiar.host.files.WINDOW_BYTES
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext

/** Reads one text from its start on, window by window, and keeps its place between two calls. */
internal class TextReader(
    private val files: ProjectFiles,
    private val entry: ReadableEntry,
    codec: TextCodec,
    encoding: TextEncoding,
    private val compute: CoroutineDispatcher,
) {
    private val decoder = codec.decoder(encoding)
    private val cutter = LineCutter()
    private var text = ReadText(encoding = encoding)

    /** Emits the text after every window until [until] bytes are read or the file ends; ends after a failure. */
    fun readTo(until: Long): Flow<Outcome<ReadText, FileError>> = flow {
        var open = !text.complete
        while (open && text.readBytes < until) {
            when (val window = files.read(entry, text.readBytes, WINDOW_BYTES)) {
                is Outcome.Failure -> {
                    emit(window)
                    open = false
                }

                is Outcome.Success -> {
                    text = withContext(compute) { text.with(window.value) }
                    emit(Outcome.Success(text))
                    open = !text.complete
                }
            }
        }
    }

    /** A window that is not full is the last one. */
    private fun ReadText.with(window: ByteArray): ReadText {
        val last = window.size < WINDOW_BYTES || readBytes + window.size >= entry.node.size
        val cut = cutter.add(decoder.decode(window))
        val rows = if (last) cut + cutter.add(decoder.finish()) + cutter.finish() else cut
        return copy(lines = lines + rows, readBytes = readBytes + window.size, complete = last)
    }
}
