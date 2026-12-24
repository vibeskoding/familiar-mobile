package com.vibeskoding.familiar.app.presentation.files

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.files.CopyError
import com.vibeskoding.familiar.host.files.FileError
import com.vibeskoding.familiar.host.files.PhoneCopies
import com.vibeskoding.familiar.host.files.ProjectFiles
import com.vibeskoding.familiar.host.files.ReadableEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Saves copies of the open file on the phone, one at a time, and tells [state] how far they are. */
internal class FileCopier(
    private val copies: PhoneCopies,
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<FileState>,
) {
    private var job: Job? = null

    fun start(files: ProjectFiles, entry: ReadableEntry, place: String) {
        job?.cancel()
        job = scope.launch {
            var written = 0L
            show(CopyState.Running(written, entry.node.size))
            val counted = files.wholeOf(entry).onEach { window ->
                if (window is Outcome.Success) {
                    written += window.value.size
                    show(CopyState.Running(written, entry.node.size))
                }
            }
            show(
                when (val copied = copies.write(place, counted)) {
                    is Outcome.Success -> CopyState.Done
                    is Outcome.Failure -> CopyState.Failed(copied.error.toProblem())
                },
            )
        }
    }

    /** Stops a running copy, or takes the message about the last one away. */
    fun dismiss() {
        job?.cancel()
        show(CopyState.None)
    }

    private fun show(copy: CopyState) = state.update { it.copy(copy = copy) }
}

private fun CopyError.toProblem(): CopyProblem = when (this) {
    CopyError.Unwritten -> CopyProblem.Unwritten
    is CopyError.Unread -> if (cause == FileError.Changed) CopyProblem.Changed else CopyProblem.Unread
}
