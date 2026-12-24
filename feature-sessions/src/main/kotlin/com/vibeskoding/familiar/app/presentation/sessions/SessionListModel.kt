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
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.session.ComputerSessions
import com.vibeskoding.familiar.host.session.SessionListError
import com.vibeskoding.familiar.host.time.WallClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapLatest
import java.text.Normalizer
import kotlin.time.Duration.Companion.minutes

/** How often the ages on screen move on. */
private val AGE_TICK = 1.minutes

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
) {
    /** True when fewer sessions may be shown than there are. */
    val isNarrowed: Boolean get() = !query.isNullOrBlank() || computerId != null || view.isBackgroundOnly
}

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
)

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
)

/** What the list is made of; every flow emits at once. */
class SessionListSources(
    val entries: Flow<List<SessionEntry>>,
    val lists: Flow<Map<Long, ComputerSessions>>,
    val connections: Flow<Map<Long, ConnectionState>>,
    val labels: Flow<Map<Long, String>>,
    /** The current project folder of each computer; it gives the icons their shape and filters nothing (US-046.1). */
    val projects: Flow<Map<Long, String>>,
)

/** The state of the session list, new after every change and every minute. It works only while it is collected. */
@OptIn(ExperimentalCoroutinesApi::class)
class SessionListModel(
    private val sources: SessionListSources,
    private val organise: OrganiseSources,
    private val clock: WallClock,
) {
    val state: Flow<SessionListUi> =
        combine(shown(), sources.lists, notices(), ages(), organise.changing) { shown, lists, notices, now, changing ->
            val isKnown = lists.isEmpty() || lists.values.any { it.rows != null }
            val sections = shown.sections.takeIf { isKnown }
            SessionListUi(sections, notices, lists.size, now, shown.controls, changing, shown.search)
        }.distinctUntilChanged()

    private class Shown(val sections: List<OverviewSection>, val controls: ListControls, val search: SessionSearch?)

    /** The newest choice wins: a list that is still being made for an older query is dropped. */
    private fun shown(): Flow<Shown> =
        combine(sources.entries, organise.marks, controls()) { entries, marks, controls ->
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
            ListControls(view, query, computerId.takeIf { it in labels }, labels, marks.groups, projects)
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
