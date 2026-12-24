package com.vibeskoding.familiar.app.sessions

import com.vibeskoding.familiar.adapter.cli.sessions.CliOutputReader
import com.vibeskoding.familiar.adapter.cli.sessions.CliScratchReader
import com.vibeskoding.familiar.adapter.cli.sessions.CliSessionChanger
import com.vibeskoding.familiar.adapter.cli.sessions.CliSessionFeed
import com.vibeskoding.familiar.adapter.cli.sessions.CliSessionLauncher
import com.vibeskoding.familiar.adapter.cli.sessions.CliSessionStarter
import com.vibeskoding.familiar.adapter.cli.sessions.CliSessionTrash
import com.vibeskoding.familiar.app.adapter.clipboard.Clipboard
import com.vibeskoding.familiar.app.data.sessions.RecordedSessionLists
import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.app.presentation.projects.ProjectSources
import com.vibeskoding.familiar.app.presentation.sessions.ComputerPorts
import com.vibeskoding.familiar.app.presentation.sessions.ListChoices
import com.vibeskoding.familiar.app.presentation.sessions.OrganiseSources
import com.vibeskoding.familiar.app.presentation.sessions.OrganiserMemories
import com.vibeskoding.familiar.app.presentation.sessions.SessionListModel
import com.vibeskoding.familiar.app.presentation.sessions.SessionListSources
import com.vibeskoding.familiar.app.presentation.sessions.SessionOrganiser
import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.project.knownProjects
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.project.ProjectMemory
import com.vibeskoding.familiar.host.session.BackgroundChoice
import com.vibeskoding.familiar.host.session.ControlPorts
import com.vibeskoding.familiar.host.session.DirectoryPorts
import com.vibeskoding.familiar.host.session.GroupMemory
import com.vibeskoding.familiar.host.session.LiveSessionControl
import com.vibeskoding.familiar.host.session.LiveSessionDirectory
import com.vibeskoding.familiar.host.session.LiveTrashControl
import com.vibeskoding.familiar.host.session.NewSessionPorts
import com.vibeskoding.familiar.host.session.NewSessions
import com.vibeskoding.familiar.host.session.SessionControl
import com.vibeskoding.familiar.host.session.SessionDirectory
import com.vibeskoding.familiar.host.session.SessionMemory
import com.vibeskoding.familiar.host.session.liveRecentOutput
import com.vibeskoding.familiar.host.session.liveScratchFiles
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * The session list, projects, agents, digest and search.
 *
 * Package P4 of docs/build/parallel-plan.md. It must not read a port of [services] while it is built.
 */
class SessionsWiring(val services: AppServices, private val compute: CoroutineDispatcher = Dispatchers.Default) {
    private val labels: Flow<Map<Long, String>> by lazy {
        services.platform.computers.computers().map { all -> all.getOrNull().orEmpty().associate { it.id to it.label } }
    }

    private val live by lazy {
        val platform = services.platform
        val kept = RecordedSessionLists({ platform.records.sessions }, platform.phoneState)
        val ports = DirectoryPorts(services.connections, CliSessionFeed, CliSessionLauncher, kept, labels)
        LiveSessionDirectory(ports, platform.clock, platform.scope)
    }

    private val changes by lazy {
        val ports = ControlPorts(services.connections, CliSessionChanger, live::readChanges)
        LiveSessionControl(ports, services.platform.scope)
    }

    private val trash by lazy {
        LiveTrashControl(services.connections, CliSessionTrash, live::readChanges, services.platform.scope)
    }

    private fun computerPorts() = ComputerPorts(
        control,
        trash,
        liveRecentOutput(services.connections, CliOutputReader),
        liveScratchFiles(services.connections, CliScratchReader),
    )

    /** Renames, moves, stops, restarts, dismisses and deletes sessions. */
    val control: SessionControl get() = changes

    /** Every session of every computer. */
    val directory: SessionDirectory get() = live

    /** The screens of this feature. */
    val feature: Feature = SessionsFeature {
        val platform = services.platform
        val memory = ProjectMemory(platform.phoneState, platform.clock)
        val sources = SessionListSources(
            entries = live.sessions(),
            lists = live.lists(),
            connections = services.connections.states(),
            labels = labels,
            projects = memory.remembered(),
        )
        val marks = SessionMemory(platform.phoneState, platform.clock)
        val groups = GroupMemory(marks, platform.phoneState, platform.clock)
        val background = BackgroundChoice(platform.phoneState)
        val choices = ListChoices()
        val memories = OrganiserMemories(marks, groups, memory, background)
        val organiser = SessionOrganiser(choices, memories, computerPorts(), platform.clock, platform.scope)
        val changing = control.running.map { it.keys }
        val organise = OrganiseSources(
            choices = choices,
            marks = marks.marks(),
            view = marks.view(),
            changing = changing,
            removed = organiser.removed,
            backgroundAccepted = background.accepted(),
        )
        SessionsParts(
            projects = projectParts(memory),
            list = SessionListModel(sources, organise, platform.clock),
            compute = compute,
            organiser = organiser,
            clipboard = Clipboard(platform.context, platform.scope),
            onRefresh = { platform.scope.launch { refreshAll() } },
        )
    }

    private fun projectParts(memory: ProjectMemory): ProjectParts {
        val platform = services.platform
        val known = combine(live.lists(), memory.remembered()) { lists, remembered ->
            knownProjects(lists.mapValues { it.value.rows.orEmpty() }, remembered)
        }.flowOn(compute)
        val ports = NewSessionPorts(services.connections, CliSessionStarter, live::readChanges) { services.prompts }
        return ProjectParts(
            sources = ProjectSources(known, memory.remembered(), labels),
            memory = memory,
            sessions = NewSessions(ports, platform.scope),
            phoneState = platform.phoneState,
            connections = services.connections,
            compute = compute,
        )
    }

    /** The person asked for it, so a computer whose automatic tries stopped is tried again too. */
    private suspend fun refreshAll() {
        services.connections.states().first()
            .filterValues { it is ConnectionState.Offline }
            .keys.forEach { services.connections.retry(it) }
        live.refresh()
    }
}
