package com.vibeskoding.familiar.app.presentation.sessions

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.connection.OfflineReason
import com.vibeskoding.familiar.core.organise.ListFilter
import com.vibeskoding.familiar.core.organise.ListView
import com.vibeskoding.familiar.core.organise.OverviewSection
import com.vibeskoding.familiar.core.organise.SessionGroup
import com.vibeskoding.familiar.core.organise.SessionMarks
import com.vibeskoding.familiar.core.organise.SessionSearch
import com.vibeskoding.familiar.core.organise.overviewOf
import com.vibeskoding.familiar.core.organise.projectOverviewOf
import com.vibeskoding.familiar.core.project.ProjectRef
import com.vibeskoding.familiar.core.project.RememberedProjects
import com.vibeskoding.familiar.core.session.BackgroundOff
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.session.ComputerSessions
import com.vibeskoding.familiar.host.session.PendingRemoval
import com.vibeskoding.familiar.host.session.SessionListError
import com.vibeskoding.familiar.host.time.WallClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.transformLatest
import java.text.Normalizer
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** How often the ages on screen move on. */
private val AGE_TICK = 1.minutes

/** How often the time that is left to take a removal back moves on. */
private val COUNTDOWN_TICK = 1.seconds

/** What one computer cannot do right now. */
sealed interface ComputerTrouble {
    data object Connecting : ComputerTrouble

    data class Reconnecting(val attempt: Int) : ComputerTrouble

    /** Automatic tries stopped, or nobody asked for the connection ([reason] is null). */
    data class Offline(val reason: OfflineReason?) : ComputerTrouble

    /** Connected, but without a list. */
    data class NoList(val problem: ListProblem) : ComputerTrouble
}

/** A computer whose sessions on screen are not live; [readAtMillis] is the time of the list, if there is one. */
data class ComputerNotice(
    val computerId: Long,
    val label: String,
    val trouble: ComputerTrouble,
    val readAtMillis: Long?,
)

/** How the list is shown now, and what the person can choose. [query] is null while nobody searches. */
@Immutable
data class ListControls(
    val view: ListView = ListView(),
    val query: String? = null,
    val computerId: Long? = null,
    val computers: Map<Long, String> = emptyMap(),
    val groups: List<SessionGroup> = emptyList(),
    /** The current project folder of each computer. */
    val projects: Map<Long, String> = emptyMap(),
    /** The short names the person gave to projects. */
    val aliases: Map<ProjectRef, String> = emptyMap(),
    val pinned: Set<ProjectRef> = emptySet(),
) {
    /** True when fewer sessions may be shown than there are. */
    val isNarrowed: Boolean get() = !query.isNullOrBlank() || computerId != null || view.isBackgroundOnly
}

/** A computer without background sessions. [isAccepted] is true when the person wants it so. */
data class BackgroundNotice(
    val computerId: Long,
    val label: String,
    val reason: BackgroundOff,
    val isAccepted: Boolean,
)

/** Everything the session list shows. [sections] is null until a first list is known. */
@Immutable
data class SessionListUi(
    val sections: List<OverviewSection>?,
    val notices: List<ComputerNotice>,
    val computerCount: Int,
    val nowMillis: Long,
    val controls: ListControls = ListControls(),
    /** The sessions that the computer is changing now. */
    val changing: Set<SessionRef> = emptySet(),
    /** Finds the parts of a name to mark; null while nobody searches. */
    val search: SessionSearch? = null,
    val background: List<BackgroundNotice> = emptyList(),
)

/** Everything the page of [project] shows; [list] holds only its sessions. */
@Immutable
data class ProjectUi(val project: ProjectRef, val list: SessionListUi)

/** What the person chose for the moment; the kept choices are in [ListView]. */
class ListChoices {
    val query = MutableStateFlow<String?>(null)
    val computerId = MutableStateFlow<Long?>(null)
}

/** What the phone keeps about the sessions, and what happens to them now. */
class OrganiseSources(
    val choices: ListChoices,
    val marks: Flow<SessionMarks>,
    val view: Flow<ListView>,
    val changing: Flow<Set<SessionRef>>,
    /** The sessions that leave the background list soon; no list shows them. */
    val removed: StateFlow<Map<SessionRef, PendingRemoval>>,
    /** The computers that stay without background sessions as their person wants it. */
    val backgroundAccepted: Flow<Set<Long>>,
)

/** The removals that can still be taken back; [secondsLeft] is the time of the first one. */
data class RemovalsUi(val sessions: List<SessionEntry>, val secondsLeft: Long)

/** What the list is made of; every flow emits at once. */
class SessionListSources(
    val entries: Flow<List<SessionEntry>>,
    val lists: Flow<Map<Long, ComputerSessions>>,
    val connections: Flow<Map<Long, ConnectionState>>,
    val labels: Flow<Map<Long, String>>,
    /** The current project of a computer gives the icons their shape and filters nothing (US-046.1). */
    val projects: Flow<RememberedProjects>,
)

/** The state of the session list, new after every change and every minute. It works only while it is collected. */
@OptIn(ExperimentalCoroutinesApi::class)
class SessionListModel(
    private val sources: SessionListSources,
    private val organise: OrganiseSources,
    private val clock: WallClock,
) {
    /** The session list of every computer. */
    val state: Flow<SessionListUi> = stateOf(shown())

    /** The removals on their way, new every second while there is one; null without any. */
    val removals: Flow<RemovalsUi?> = organise.removed.transformLatest { pending ->
        val first = pending.values.minOfOrNull { it.endsAtMillis }
        if (first == null) {
            emit(null)
        } else {
            while (true) {
                val left = (first - clock.nowMillis()).coerceAtLeast(0).milliseconds
                emit(RemovalsUi(pending.values.map { it.session }, left.inWholeSeconds))
                delay(COUNTDOWN_TICK)
            }
        }
    }

    /** The sessions of [project] by folder (US-044.4). */
    fun stateOf(project: ProjectRef): Flow<SessionListUi> = stateOf(
        combine(listed(), organise.marks, controls()) { entries, marks, controls ->
            val plain = controls.copy(view = ListView(), query = null, computerId = null)
            Shown(projectOverviewOf(entries, project, marks), plain, search = null)
        },
    )

    /** Every session but the ones that are leaving. */
    private fun listed(): Flow<List<SessionEntry>> = combine(sources.entries, organise.removed) { entries, removed ->
        entries.filter { it.ref !in removed }
    }

    private fun stateOf(shown: Flow<Shown>): Flow<SessionListUi> = combine(
        shown,
        sources.lists,
        notices(),
        ages(),
        organise.changing,
    ) { now, lists, notices, nowMillis, changing ->
        val isKnown = lists.isEmpty() || lists.values.any { it.rows != null }
        val sections = now.sections.takeIf { isKnown }
        SessionListUi(sections, notices, lists.size, nowMillis, now.controls, changing, now.search)
    }.combine(background()) { ui, background -> ui.copy(background = background) }.distinctUntilChanged()

    private fun background(): Flow<List<BackgroundNotice>> =
        combine(sources.lists, sources.labels, organise.backgroundAccepted) { lists, labels, accepted ->
            lists.values.mapNotNull { list ->
                val id = list.computerId
                list.backgroundOff?.let { BackgroundNotice(id, labels[id].orEmpty(), it, id in accepted) }
            }
        }

    private class Shown(val sections: List<OverviewSection>, val controls: ListControls, val search: SessionSearch?)

    /** The newest choice wins: a list that is still being made for an older query is dropped. */
    private fun shown(): Flow<Shown> = combine(listed(), organise.marks, controls()) { entries, marks, controls ->
        Triple(entries, marks, controls)
    }.mapLatest { (entries, marks, controls) ->
        val search = controls.query?.let { SessionSearch(it, ::withoutAccents) }?.takeUnless { it.matchesAll }
        val filter = ListFilter(controls.view, search, controls.computerId)
        Shown(overviewOf(entries, controls.projects, marks, filter), controls, search)
    }

    private fun controls(): Flow<ListControls> {
        val chosen = combine(organise.view, organise.choices.query, organise.choices.computerId, ::Triple)
        return combine(chosen, sources.labels, organise.marks, sources.projects) { choice, labels, marks, projects ->
            val (view, query, computerId) = choice
            ListControls(
                view = view,
                query = query,
                computerId = computerId.takeIf { it in labels },
                computers = labels,
                groups = marks.groups,
                projects = projects.current,
                aliases = projects.aliases,
                pinned = projects.pinned,
            )
        }
    }

    private fun notices(): Flow<List<ComputerNotice>> =
        combine(sources.lists, sources.connections, sources.labels) { lists, connections, labels ->
            lists.values.mapNotNull { list ->
                troubleOf(connections[list.computerId], list.problem)?.let {
                    ComputerNotice(list.computerId, labels[list.computerId].orEmpty(), it, list.readAtMillis)
                }
            }
        }

    private fun ages(): Flow<Long> = flow {
        while (true) {
            emit(clock.nowMillis())
            delay(AGE_TICK)
        }
    }
}

private fun withoutAccents(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFD)

/** Null while the computer is connected and gives its list. */
internal fun troubleOf(connection: ConnectionState?, problem: SessionListError?): ComputerTrouble? = when (connection) {
    is ConnectionState.Online ->
        problem?.takeUnless { it.isInterruption }?.let { ComputerTrouble.NoList(problemOf(it)) }

    ConnectionState.Connecting -> ComputerTrouble.Connecting

    is ConnectionState.Reconnecting -> ComputerTrouble.Reconnecting(connection.attempt)

    is ConnectionState.Offline -> ComputerTrouble.Offline(connection.reason)

    ConnectionState.Idle, ConnectionState.Suspended, null -> ComputerTrouble.Offline(reason = null)
}

/**
 * True when the feed only stopped: the connection broke, which the connection says better, or a newer channel took its
 * place. It starts again by itself.
 */
private val SessionListError.isInterruption: Boolean
    get() = this is SessionListError.Transport && (cause == HostError.NotConnected || cause is HostError.Rejected)
