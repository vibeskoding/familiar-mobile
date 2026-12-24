package com.vibeskoding.familiar.app.presentation.sessions

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.connection.OfflineReason
import com.vibeskoding.familiar.core.session.OverviewSection
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.overviewOf
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.session.ComputerSessions
import com.vibeskoding.familiar.host.session.SessionListError
import com.vibeskoding.familiar.host.time.WallClock
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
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

/** Everything the session list shows. [sections] is null until a first list is known. */
@Immutable
data class SessionListUi(
    val sections: List<OverviewSection>?,
    val notices: List<ComputerNotice>,
    val computerCount: Int,
    val nowMillis: Long,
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
class SessionListModel(private val sources: SessionListSources, private val clock: WallClock) {
    val state: Flow<SessionListUi> =
        combine(sections(), sources.lists, notices(), ages()) { sections, lists, notices, now ->
            val isKnown = lists.isEmpty() || lists.values.any { it.rows != null }
            SessionListUi(sections.takeIf { isKnown }, notices, lists.size, now)
        }.distinctUntilChanged()

    private fun sections(): Flow<List<OverviewSection>> = combine(sources.entries, sources.projects, ::overviewOf)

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
