package com.vibeskoding.familiar.host.session

import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.time.WallClock
import com.vibeskoding.familiar.host.transport.HostTimings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/** How long the lists stay live after the last screen left, so that moving between screens does not start over. */
private val LINGER = 5.seconds

/** How much a new round reads: what changed since the last list, or every conversation again. */
private enum class ReadScope { Changes, Everything }

/** A request to read now; the [number] makes two requests of the same [scope] different. */
private data class Round(val number: Int, val scope: ReadScope)

/** What the directory reads from: connections, the agent's feed, the list kept on the phone, and names. */
public class DirectoryPorts(
    public val connections: HostConnections,
    public val feed: SessionFeed,
    public val launcher: SessionLauncher,
    public val cache: SessionListCache,
    /** The name the person gave each saved computer, by its id. */
    public val labels: Flow<Map<Long, String>>,
)

/**
 * The session lists of every saved computer. The lists kept on the phone come first; then each computer is followed
 * for as long as somebody collects [lists]. A computer that the person disconnected stays so: after the first try, a
 * lost connection is only waited for, never opened again from here, until [refresh]. Space O(sessions).
 */
public class LiveSessionDirectory(private val ports: DirectoryPorts, clock: WallClock, scope: CoroutineScope) :
    SessionDirectory {
    private val current = CurrentLists(ports.cache, clock)
    private val rounds = MutableStateFlow(Round(0, ReadScope.Changes))
    private val launches = SessionLaunches(ports.connections, ports.launcher, scope)

    private val live: Flow<Map<Long, ComputerSessions>> = channelFlow { run() }
        .shareIn(scope, SharingStarted.WhileSubscribed(LINGER.inWholeMilliseconds), replay = 1)

    /** The list of every saved computer by its id; emits now and after every change. */
    public fun lists(): Flow<Map<Long, ComputerSessions>> = live

    override fun sessions(): Flow<List<SessionEntry>> = combine(live, ports.labels) { lists, labels ->
        lists.values.flatMap { list -> entriesOf(list, labels[list.computerId].orEmpty()) }
    }.distinctUntilChanged()

    override fun session(ref: SessionRef): Flow<SessionEntry?> =
        sessions().map { all -> all.find { it.ref == ref } }.distinctUntilChanged()

    override suspend fun refresh() {
        rounds.update { Round(it.number + 1, ReadScope.Everything) }
    }

    /** Something was just started or ended on a computer: the next round begins now, and reads only what changed. */
    public fun readChanges(): Unit = rounds.update { Round(it.number + 1, ReadScope.Changes) }

    override suspend fun wake(session: SessionRef): Outcome<SessionRef, WakeError> = when (val row = rowOf(session)) {
        null -> Outcome.Failure(WakeError.Host(HostError.NotFound(session.sessionId)))

        else -> launches.wake(session, row).also { result ->
            if (result is Outcome.Success) readChanges()
        }
    }

    /** The row on the lists, or the one a first reading brings when nothing was listed yet. */
    private suspend fun rowOf(session: SessionRef): SessionRow? = withTimeoutOrNull(HostTimings.refreshAfterProblem) {
        session(session).filterNotNull().first().row
    }

    private suspend fun ProducerScope<Map<Long, ComputerSessions>>.run() {
        // Starts with the first lists, so that nobody sees an empty map before the kept lists are read.
        val output = launch(start = CoroutineStart.LAZY) { current.all.collect { send(it) } }
        val followers = mutableMapOf<Long, Job>()
        ports.connections.states().map { it.keys }.distinctUntilChanged().collect { saved ->
            (followers.keys - saved).forEach { id -> followers.remove(id)?.cancel() }
            current.keepOnly(saved)
            output.start()
            (saved - followers.keys).forEach { id -> followers[id] = launch { followAcrossRefreshes(id) } }
        }
    }

    private suspend fun followAcrossRefreshes(computerId: Long) {
        val first = rounds.value
        rounds.collectLatest { round ->
            val readsAll = round != first && round.scope == ReadScope.Everything
            var known = if (readsAll) emptyList() else current.knownRows(computerId)
            while (true) {
                follow(computerId, known)
                awaitNextConnection(computerId)
                known = current.knownRows(computerId)
            }
        }
    }

    /** Returns when the computer is online again, or after a pause when only the feed ended. */
    private suspend fun awaitNextConnection(computerId: Long) {
        val states = ports.connections.states().map { it[computerId] is ConnectionState.Online }
        withTimeoutOrNull(HostTimings.refreshAfterProblem) { states.first { isOnline -> !isOnline } }
        states.first { isOnline -> isOnline }
    }

    /** One connection from its start to its end. */
    private suspend fun follow(computerId: Long, known: List<SessionRow>) {
        when (val link = ports.connections.link(computerId)) {
            is Outcome.Failure -> current.fail(computerId, SessionListError.Transport(link.error))

            is Outcome.Success -> ports.feed.follow(link.value, known).collect { reading ->
                when (reading) {
                    is Outcome.Failure -> current.fail(computerId, reading.error)
                    is Outcome.Success -> current.take(computerId, reading.value, known)
                }
            }
        }
    }
}

/** The rows of [list] that can be named; a row without a usable id cannot be opened, so no screen shows it. O(rows). */
private fun entriesOf(list: ComputerSessions, label: String): List<SessionEntry> = list.rows.orEmpty()
    .mapNotNull { row ->
        (row.sessionId ?: row.id)?.let { SessionId.parse(it).getOrNull() }
            ?.let { SessionEntry(SessionRef(list.computerId, it), label, row) }
    }
    .distinctBy { it.ref }
