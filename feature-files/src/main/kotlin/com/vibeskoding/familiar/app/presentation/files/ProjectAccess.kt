package com.vibeskoding.familiar.app.presentation.files

import com.vibeskoding.familiar.core.files.FolderProblem
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.core.result.mapError
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.files.AgentPlacesSource
import com.vibeskoding.familiar.host.files.FileError
import com.vibeskoding.familiar.host.files.GitReader
import com.vibeskoding.familiar.host.files.ProjectFiles
import com.vibeskoding.familiar.host.session.SessionDirectory
import kotlinx.coroutines.flow.first

/** The open project of one session: its guarded [files] and its [git], over one live connection. */
class OpenProject(val files: ProjectFiles, val git: GitReader) {
    val root: String get() = files.rules.project
}

/** Opens the project folder of a session. */
class ProjectAccess(
    private val connections: HostConnections,
    private val sessions: SessionDirectory,
    private val places: AgentPlacesSource,
) {
    /** Connects first when needed. A session without a folder has no project. */
    suspend fun open(session: SessionRef): Outcome<OpenProject, FileError> {
        val folder = sessions.session(session).first()?.row?.cwd
            ?: return Outcome.Failure(FileError.NotFound)
        return connections.link(session.computerId).mapError(FileError::Host).flatMap { link -> open(link, folder) }
    }

    private suspend fun open(link: HostLink, folder: String): Outcome<OpenProject, FileError> =
        ProjectFiles.open(link, folder, places).map { OpenProject(it, GitReader(link)) }
}

/** What the person is told; the exact cause does not change what they can do. */
internal fun FileError.toProblem(): FolderProblem = when (this) {
    FileError.NotFound -> FolderProblem.NotFound

    FileError.NotAllowed -> FolderProblem.NotAllowed

    FileError.Changed, FileError.NoSpace -> FolderProblem.Failed

    is FileError.Host -> when (cause) {
        HostError.NotConnected -> FolderProblem.NotConnected

        HostError.TimedOut,
        is HostError.Failed,
        is HostError.NotFound,
        is HostError.Rejected,
        is HostError.Unsupported,
        -> FolderProblem.Failed
    }
}
