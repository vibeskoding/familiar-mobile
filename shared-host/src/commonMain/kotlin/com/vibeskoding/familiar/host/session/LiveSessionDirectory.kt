package com.vibeskoding.familiar.host.session

import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/** How long the lists stay live after the last screen left, so that moving between screens does not start over. */
private val LINGER = 5.seconds

/** What the directory reads from: connections, the agent's feed, the list kept on the phone, and names. */
public class DirectoryPorts(
    public val connections: HostConnections,
    public val feed: SessionFeed,
    public val cache: SessionListCache,
    /** The name the person gave each saved computer, by its id. */
    public val labels: Flow<Map<Long, String>>,
)

/**
 * The session lists of every saved computer. The lists kept on the phone come first; then each computer is followed
 * for as long as somebody collects [lists]. A computer that the person disconnected stays so: after the first try, a
 * lost connection is only waited for, never opened again from here, until [refresh]. Space O(sessions).
 */
public class LiveSessionDirectory(
    private val ports: DirectoryPorts,
    private val clock: WallClock,
    scope: CoroutineScope,
) : SessionDirectory {
    private val current = MutableStateFlow<Map<Long, ComputerSessions>>(emptyMap())
    private val refreshes = MutableStateFlow(0)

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
        refreshes.update { it + 1 }
    }

    private suspend fun ProducerScope<Map<Long, ComputerSessions>>.run() {
        // Starts with the first lists, so that nobody sees an empty map before the kept lists are read.
        val output = launch(start = CoroutineStart.LAZY) { current.collect { send(it) } }
        val followers = mutableMapOf<Long, Job>()
        ports.connections.states().map { it.keys }.distinctUntilChanged().collect { saved ->
            (followers.keys - saved).forEach { id -> followers.remove(id)?.cancel() }
            val kept = saved.associateWith { current.value[it] ?: ports.cache.load(it) ?: ComputerSessions(it) }
            current.update { lists -> kept + lists.filterKeys { it in saved } }
            output.start()
            (saved - followers.keys).forEach { id -> followers[id] = launch { followAcrossRefreshes(id) } }
        }
    }

    private suspend fun followAcrossRefreshes(computerId: Long) {
        val first = refreshes.value
        refreshes.collectLatest { count ->
            var known = if (count == first) knownRows(computerId) else emptyList()
            while (true) {
                follow(computerId, known)
                awaitNextConnection(computerId)
                known = knownRows(computerId)
            }
        }
    }

    /** Returns when the computer is online again, or after a pause when only the feed ended. */
    private suspend fun awaitNextConnection(computerId: Long) {
        val states = ports.connections.states().map { it[computerId] is ConnectionState.Online }
        withTimeoutOrNull(HostTimings.refreshAfterProblem) { states.first { isOnline -> !isOnline } }
        states.first { isOnline -> isOnline }
    }

    /** The rows a new connection may build on: only a complete list, because a gap in it would never be filled. */
    private fun knownRows(computerId: Long): List<SessionRow> =
        current.value[computerId]?.takeIf { it.isComplete }?.rows.orEmpty()

    /** One connection from its start to its end. */
    private suspend fun follow(computerId: Long, known: List<SessionRow>) {
        when (val link = ports.connections.link(computerId)) {
            is Outcome.Failure -> record(computerId) { it.copy(problem = SessionListError.Transport(link.error)) }

            is Outcome.Success -> ports.feed.follow(link.value, known).collect { reading ->
                when (reading) {
                    is Outcome.Failure -> record(computerId) { it.copy(problem = reading.error) }
                    is Outcome.Success -> take(computerId, reading.value, known)
                }
            }
        }
    }

    private suspend fun take(computerId: Long, reading: SessionReading, known: List<SessionRow>) {
        val shown = current.value[computerId]?.rows
        val rows = if (reading.isComplete || known.isNotEmpty() || shown == null) {
            reading.rows
        } else {
            laidOver(shown, reading.rows)
        }
        val list = ComputerSessions(computerId, rows, clock.nowMillis(), reading.isComplete)
        record(computerId) { list }
        if (reading.isComplete) ports.cache.save(list)
    }

    private fun record(computerId: Long, change: (ComputerSessions) -> ComputerSessions) {
        current.update { lists -> lists[computerId]?.let { lists + (computerId to change(it)) } ?: lists }
    }
}

/** The rows of [list] that can be named; a row without a usable id cannot be opened, so no screen shows it. O(rows). */
private fun entriesOf(list: ComputerSessions, label: String): List<SessionEntry> = list.rows.orEmpty()
    .mapNotNull { row ->
        (row.sessionId ?: row.id)?.let { SessionId.parse(it).getOrNull() }
            ?.let { SessionEntry(SessionRef(list.computerId, it), label, row) }
    }
    .distinctBy { it.ref }

/**
 * The live rows of a partial reading over the [shown] ones: a conversation that is live now says so at once, one that
 * is not listed any more is only a saved one, and none leaves before the reading is complete. O(shown + live).
 */
private fun laidOver(shown: List<SessionRow>, live: List<SessionRow>): List<SessionRow> {
    val liveById = live.associateBy { it.sessionId }
    val shownIds = shown.mapNotNullTo(mutableSetOf()) { it.sessionId }
    val rest = live.filter { it.sessionId == null || it.sessionId !in shownIds }
    return rest + shown.map { old -> liveById[old.sessionId]?.withFactsOf(old) ?: old.asSaved() }
}

private fun SessionRow.withFactsOf(old: SessionRow): SessionRow = copy(
    title = title ?: old.title,
    lastActivity = lastActivity ?: old.lastActivity,
    forkedFrom = forkedFrom ?: old.forkedFrom,
)

private fun SessionRow.asSaved(): SessionRow = copy(
    kind = null,
    state = null,
    status = null,
    waitingFor = null,
    pid = null,
    inPanel = false,
    inOtherWindow = false,
)
