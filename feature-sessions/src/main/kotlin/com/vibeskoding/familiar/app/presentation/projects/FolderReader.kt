package com.vibeskoding.familiar.app.presentation.projects

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.result.mapError
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.files.FileError
import com.vibeskoding.familiar.host.files.RemoteEntry
import com.vibeskoding.familiar.host.files.RemoteKind
import com.vibeskoding.familiar.host.project.FolderState
import com.vibeskoding.familiar.host.project.checkFolders
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** The folder where a new channel of the computer starts: the home folder. */
private const val START_FOLDER = "."

/** The content of one folder so far; [isWhole] is true for the last one. */
internal data class FolderPage(val rows: List<FolderRow>, val isWhole: Boolean)

/** Reads the folders of one computer for the picker; [reach] gives its live connection. */
class FolderReader(private val reach: suspend () -> Outcome<HostLink, HostError>) {
    suspend fun home(): Outcome<String, FolderProblem> = resolved(START_FOLDER)

    /** The real path of the folder [path]; a link counts as what it leads to (US-045.2). */
    suspend fun folderAt(path: String): Outcome<String, FolderProblem> {
        val link = when (val reached = reach()) {
            is Outcome.Failure -> return Outcome.Failure(FolderProblem.NoConnection)
            is Outcome.Success -> reached.value
        }
        return when (val entry = link.files.stat(path)) {
            is Outcome.Failure -> Outcome.Failure(problemOf(entry.error))

            is Outcome.Success ->
                if (entry.value.kind == RemoteKind.Folder) resolved(path) else Outcome.Failure(FolderProblem.NotAFolder)
        }
    }

    private suspend fun resolved(path: String): Outcome<String, FolderProblem> = when (val link = reach()) {
        is Outcome.Failure -> Outcome.Failure(FolderProblem.NoConnection)
        is Outcome.Success -> link.value.files.resolve(path).mapError(::problemOf)
    }

    /**
     * The entries of [folder]: the first page at once, then all of them, and at last with what a link leads to and
     * which folders are locked. Each is sorted once, so n entries take O(n log n).
     */
    internal fun content(folder: String): Flow<Outcome<FolderPage, FolderProblem>> = flow {
        val link = when (val reached = reach()) {
            is Outcome.Failure -> return@flow emit(Outcome.Failure(FolderProblem.NoConnection))
            is Outcome.Success -> reached.value
        }
        val entries = mutableListOf<RemoteEntry>()
        var problem: FolderProblem? = null
        link.files.list(folder).collect { page ->
            when (page) {
                is Outcome.Failure -> problem = problemOf(page.error)

                is Outcome.Success -> {
                    entries += page.value
                    if (entries.size == page.value.size) emit(pageOf(entries, emptyMap(), isWhole = false))
                }
            }
        }
        problem?.let { return@flow emit(Outcome.Failure(it)) }
        emit(pageOf(entries, emptyMap(), isWhole = false))
        val unsure = entries.filter { it.kind == RemoteKind.Folder || it.kind == RemoteKind.Link }.map { it.path }
        emit(pageOf(entries, link.checkFolders(unsure).getOrNull().orEmpty(), isWhole = true))
    }
}

private fun pageOf(
    entries: List<RemoteEntry>,
    states: Map<String, FolderState>,
    isWhole: Boolean,
): Outcome<FolderPage, FolderProblem> {
    val rows = entries.map { FolderRow(it.path, it.name, kindOf(it.kind, states[it.path])) }
    val order = compareBy<FolderRow> { it.kind == FolderRowKind.File }.thenBy { it.name.lowercase() }.thenBy { it.name }
    return Outcome.Success(FolderPage(rows.sortedWith(order), isWhole))
}

/** A folder counts as usable until the computer says something else; a link does not. */
private fun kindOf(kind: RemoteKind, state: FolderState?): FolderRowKind = when {
    state == FolderState.Locked -> FolderRowKind.Locked
    kind == RemoteKind.Folder -> FolderRowKind.Folder
    kind == RemoteKind.Link && state == FolderState.Usable -> FolderRowKind.LinkedFolder
    else -> FolderRowKind.File
}

private fun problemOf(error: FileError): FolderProblem = when (error) {
    FileError.NotFound -> FolderProblem.NotFound
    FileError.NotAllowed -> FolderProblem.NotAllowed
    FileError.Changed, FileError.NoSpace, is FileError.Host -> FolderProblem.NoConnection
}
