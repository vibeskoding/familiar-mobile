package com.vibeskoding.familiar.app.sessions

import com.vibeskoding.familiar.app.presentation.projects.FolderModel
import com.vibeskoding.familiar.app.presentation.projects.FolderReader
import com.vibeskoding.familiar.app.presentation.projects.NewSessionModel
import com.vibeskoding.familiar.app.presentation.projects.ProjectSources
import com.vibeskoding.familiar.core.project.ProjectRef
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.data.PhoneState
import com.vibeskoding.familiar.host.project.FolderState
import com.vibeskoding.familiar.host.project.ProjectMemory
import com.vibeskoding.familiar.host.project.checkFolders
import com.vibeskoding.familiar.host.session.NewSessions
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.map

/** What the screens about projects and new sessions work with. */
internal class ProjectParts(
    private val sources: ProjectSources,
    private val memory: ProjectMemory,
    private val sessions: NewSessions,
    private val phoneState: PhoneState,
    private val connections: HostConnections,
    private val compute: CoroutineDispatcher,
) {
    fun newSession() = NewSessionModel(sources, memory, sessions, phoneState)

    fun folders(computerId: Long, startAt: String?) = FolderModel(
        reader = FolderReader { connections.link(computerId) },
        projects = sources.known.map { known -> known.filter { it.ref.computerId == computerId } },
        startAt = startAt,
        compute = compute,
    )

    /** False only when the computer says that the folder is not there; without an answer it counts as there. */
    suspend fun exists(project: ProjectRef): Boolean {
        val states = connections.link(project.computerId).getOrNull()?.checkFolders(listOf(project.folder))?.getOrNull()
        return states?.get(project.folder).let { it != FolderState.Gone && it != FolderState.NoFolder }
    }
}
