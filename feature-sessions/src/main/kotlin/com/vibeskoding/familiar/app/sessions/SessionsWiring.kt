package com.vibeskoding.familiar.app.sessions

import com.vibeskoding.familiar.adapter.cli.sessions.CliSessionFeed
import com.vibeskoding.familiar.adapter.cli.sessions.CliSessionLauncher
import com.vibeskoding.familiar.app.adapter.clipboard.Clipboard
import com.vibeskoding.familiar.app.data.sessions.RecordedSessionLists
import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.app.presentation.sessions.SessionListModel
import com.vibeskoding.familiar.app.presentation.sessions.SessionListSources
import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.session.DirectoryPorts
import com.vibeskoding.familiar.host.session.LiveSessionDirectory
import com.vibeskoding.familiar.host.session.SessionDirectory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * The session list, projects, agents, digest and search.
 *
 * Package P4 of docs/build/parallel-plan.md. It must not read a port of [services] while it is built.
 */
class SessionsWiring(val services: AppServices) {
    private val labels: Flow<Map<Long, String>> by lazy {
        services.platform.computers.computers().map { all -> all.getOrNull().orEmpty().associate { it.id to it.label } }
    }

    private val live by lazy {
        val platform = services.platform
        val kept = RecordedSessionLists({ platform.records.sessions }, platform.phoneState)
        val ports = DirectoryPorts(services.connections, CliSessionFeed, CliSessionLauncher, kept, labels)
        LiveSessionDirectory(ports, platform.clock, platform.scope)
    }

    /** Every session of every computer. */
    val directory: SessionDirectory get() = live

    /** The screens of this feature. */
    val feature: Feature = SessionsFeature {
        val platform = services.platform
        val sources = SessionListSources(live.sessions(), live.lists(), services.connections.states(), labels)
        SessionsParts(
            list = SessionListModel(sources, platform.clock),
            clipboard = Clipboard(platform.context, platform.scope),
            onRefresh = { platform.scope.launch { refreshAll() } },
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
