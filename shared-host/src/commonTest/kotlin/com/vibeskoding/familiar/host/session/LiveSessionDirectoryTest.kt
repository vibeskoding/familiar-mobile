package com.vibeskoding.familiar.host.session

import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.connection.OfflineReason
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.connection.HostLink
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class LiveSessionDirectoryTest {
    private val online = ConnectionState.Online(0)

    private class Connections(vararg ids: Long) : HostConnections {
        val states = MutableStateFlow<Map<Long, ConnectionState>>(ids.associateWith { ConnectionState.Idle })
        val asked = mutableListOf<Long>()
        var canConnect = true

        override fun states(): Flow<Map<Long, ConnectionState>> = states

        override suspend fun link(computerId: Long): Outcome<HostLink, HostError> {
            asked += computerId
            if (!canConnect) return Outcome.Failure(HostError.NotConnected)
            set(computerId, ConnectionState.Online(0))
            return Outcome.Success(UnusedLink)
        }

        fun set(id: Long, state: ConnectionState) {
            states.value += id to state
        }

        override suspend fun retry(computerId: Long) = Unit

        override suspend fun disconnect(computerId: Long) = Unit
    }

    /** Each follow gets its own channel; [known] records what each was started with. */
    private class Feed : SessionFeed {
        val known = mutableListOf<List<SessionRow>>()
        var channel = Channel<Outcome<SessionReading, SessionListError>>(Channel.UNLIMITED)

        override fun follow(link: HostLink, known: List<SessionRow>): Flow<Outcome<SessionReading, SessionListError>> {
            this.known += known
            channel = Channel(Channel.UNLIMITED)
            return channel.receiveAsFlow()
        }

        fun says(isComplete: Boolean, vararg ids: String) {
            channel.trySend(Outcome.Success(SessionReading(ids.map { SessionRow(sessionId = it) }, isComplete)))
        }
    }

    private class Cache(private val kept: Map<Long, ComputerSessions> = emptyMap()) : SessionListCache {
        val saved = mutableListOf<ComputerSessions>()

        override suspend fun load(computerId: Long): ComputerSessions? = kept[computerId]

        override suspend fun save(list: ComputerSessions) {
            saved += list
        }
    }

    private val connections = Connections(1)
    private val feed = Feed()
    private val launched = mutableListOf<SessionRow>()
    private val launcher = SessionLauncher { _, row ->
        launched += row
        Outcome.Success(Unit)
    }
    private val session = SessionRef(1, checkNotNull(SessionId.parse("a").getOrNull()))

    private fun TestScope.directory(cache: Cache = Cache()): LiveSessionDirectory {
        val labels = MutableStateFlow(mapOf(1L to "desk", 2L to "lab"))
        return LiveSessionDirectory(DirectoryPorts(connections, feed, launcher, cache, labels), { 42 }, backgroundScope)
    }

    private fun TestScope.watch(directory: LiveSessionDirectory): MutableList<List<String>> {
        val seen = mutableListOf<List<String>>()
        backgroundScope.launch {
            directory.sessions().collect { all -> seen += all.map { "${it.computerLabel}/${it.ref.sessionId}" } }
        }
        runCurrent()
        return seen
    }

    private fun keptList(vararg ids: String) =
        mapOf(1L to ComputerSessions(1, ids.map { SessionRow(sessionId = it) }, readAtMillis = 7, isComplete = true))

    @Test
    fun theKeptListIsShownFirstAndIsWhatTheFeedBuildsOn() = runTest {
        val cache = Cache(keptList("a", "b"))
        val seen = watch(directory(cache))
        assertEquals(listOf("desk/a", "desk/b"), seen.last())
        assertEquals(listOf(listOf("a", "b")), feed.known.map { rows -> rows.map { it.sessionId } })
        feed.says(isComplete = true, "b", "c")
        runCurrent()
        assertEquals(listOf("desk/b", "desk/c"), seen.last())
        assertEquals(listOf(42L), cache.saved.map { it.readAtMillis })
    }

    @Test
    fun aPartialListShowsOnAnEmptyScreenButIsNotKept() = runTest {
        val cache = Cache()
        val directory = directory(cache)
        val seen = watch(directory)
        feed.says(isComplete = false, "a")
        runCurrent()
        assertEquals(listOf("desk/a"), seen.last())
        assertEquals(emptyList(), cache.saved)
        directory.refresh()
        runCurrent()
        assertEquals(emptyList(), feed.known.last())
    }

    @Test
    fun refreshReadsEverythingAgainWithoutEmptyingTheScreen() = runTest {
        val directory = directory(Cache(keptList("a", "b")))
        val seen = watch(directory)
        directory.refresh()
        runCurrent()
        assertEquals(listOf(2, 0), feed.known.map { it.size })
        feed.says(isComplete = false, "a", "new")
        runCurrent()
        assertEquals(listOf("desk/new", "desk/a", "desk/b"), seen.last())
        feed.says(isComplete = true, "a")
        runCurrent()
        assertEquals(listOf("desk/a"), seen.last())
    }

    @Test
    fun aKeptListThatIsOnlyForDisplayTakesTheLiveStatesAtOnce() = runTest {
        val job = SessionRow(sessionId = "a", kind = SessionRow.KIND_BACKGROUND, state = "working", title = "A")
        val kept = ComputerSessions(1, listOf(job, job.copy(sessionId = "b", title = "B", lastActivity = 5)))
        val rows = mutableListOf<List<SessionRow>>()
        val directory = directory(Cache(mapOf(1L to kept)))
        backgroundScope.launch { directory.sessions().collect { all -> rows += all.map { it.row } } }
        runCurrent()
        assertEquals(listOf(emptyList()), feed.known)
        val live = SessionRow(sessionId = "a", kind = SessionRow.KIND_BACKGROUND, state = "blocked")
        feed.channel.trySend(Outcome.Success(SessionReading(listOf(live), isComplete = false)))
        runCurrent()
        val expected = listOf(live.copy(title = "A"), SessionRow(sessionId = "b", title = "B", lastActivity = 5))
        assertEquals(expected, rows.last())
    }

    @Test
    fun aProblemKeepsTheOlderListAndGoesAwayWithTheNextOne() = runTest {
        val directory = directory(Cache(keptList("a")))
        val lists = mutableListOf<Map<Long, ComputerSessions>>()
        backgroundScope.launch { directory.lists().toList(lists) }
        runCurrent()
        feed.channel.trySend(Outcome.Failure(SessionListError.CommandNotFound))
        runCurrent()
        assertEquals(SessionListError.CommandNotFound, lists.last()[1]?.problem)
        assertEquals(1, lists.last()[1]?.rows?.size)
        feed.says(isComplete = true)
        runCurrent()
        assertNull(lists.last()[1]?.problem)
        assertEquals(emptyList(), lists.last()[1]?.rows)
    }

    @Test
    fun aLostConnectionIsWaitedForAndNeverOpenedFromHere() = runTest {
        watch(directory())
        feed.says(isComplete = true, "a")
        runCurrent()
        connections.set(1, ConnectionState.Idle)
        feed.channel.close()
        advanceTimeBy(5.minutes)
        assertEquals(1, connections.asked.size)
        connections.set(1, online)
        runCurrent()
        assertEquals(2, connections.asked.size)
        assertEquals(listOf("a"), feed.known.last().map { it.sessionId })
    }

    @Test
    fun aFeedThatEndsOnALiveConnectionStartsAgainAfterAPause() = runTest {
        watch(directory())
        feed.channel.close()
        advanceTimeBy(14.seconds)
        assertEquals(1, feed.known.size)
        advanceTimeBy(2.seconds)
        assertEquals(2, feed.known.size)
    }

    @Test
    fun aComputerThatCannotBeReachedSaysSo() = runTest {
        connections.canConnect = false
        connections.set(1, ConnectionState.Offline(OfflineReason.Unreachable))
        val lists = mutableListOf<Map<Long, ComputerSessions>>()
        val directory = directory()
        backgroundScope.launch { directory.lists().toList(lists) }
        advanceTimeBy(1.minutes)
        assertEquals(SessionListError.Transport(HostError.NotConnected), lists.last()[1]?.problem)
        assertEquals(1, connections.asked.size)
    }

    @Test
    fun computersComeAndGoAndNothingRunsWithoutAScreen() = runTest {
        val directory = directory()
        runCurrent()
        assertEquals(emptyList(), connections.asked)
        val seen = mutableListOf<Int>()
        val screen = backgroundScope.launch { directory.lists().collect { seen += it.size } }
        runCurrent()
        connections.set(2, ConnectionState.Idle)
        runCurrent()
        assertEquals(listOf(1L, 2L), connections.asked)
        connections.states.value = mapOf(2L to online)
        runCurrent()
        assertEquals(1, seen.last())
        screen.cancel()
        advanceTimeBy(6.seconds)
        connections.set(3, ConnectionState.Idle)
        runCurrent()
        assertEquals(listOf(1L, 2L), connections.asked)
    }

    @Test
    fun aRowWithoutAUsableIdIsNoEntryAndTwoWithOneIdAreOne() = runTest {
        val seen = watch(directory())
        val rows = listOf(
            SessionRow(name = "x"),
            SessionRow(id = "j"),
            SessionRow(sessionId = "../e"),
            SessionRow(id = "j"),
        )
        feed.channel.trySend(Outcome.Success(SessionReading(rows, isComplete = true)))
        runCurrent()
        assertEquals(listOf("desk/j"), seen.last())
    }

    @Test
    fun aFinishedLaunchReadsTheChangesAtOnce() = runTest {
        val directory = directory(Cache(keptList("a")))
        watch(directory)
        assertEquals(Outcome.Success(session), directory.wake(session))
        runCurrent()
        assertEquals(listOf("a"), launched.map { it.sessionId })
        assertEquals(listOf(1, 1), feed.known.map { it.size })
    }

    @Test
    fun aSessionThatIsNotListedIsNotLaunched() = runTest {
        val result = directory(Cache(keptList("b"))).wake(session)
        assertEquals(Outcome.Failure(WakeError.Host(HostError.NotFound(session.sessionId))), result)
        assertEquals(emptyList(), launched)
    }
}
