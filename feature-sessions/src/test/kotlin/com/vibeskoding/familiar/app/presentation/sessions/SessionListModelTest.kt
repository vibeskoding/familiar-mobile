package com.vibeskoding.familiar.app.presentation.sessions

import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.connection.OfflineReason
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.organise.ListView
import com.vibeskoding.familiar.core.organise.SessionMarks
import com.vibeskoding.familiar.core.project.ProjectRef
import com.vibeskoding.familiar.core.project.RememberedProjects
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.BackgroundOff
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.session.ComputerSessions
import com.vibeskoding.familiar.host.session.PendingRemoval
import com.vibeskoding.familiar.host.session.SessionListError
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class SessionListModelTest {
    private val online = ConnectionState.Online(0)
    private val lists = MutableStateFlow(mapOf(1L to ComputerSessions(1)))
    private val connections = MutableStateFlow<Map<Long, ConnectionState>>(mapOf(1L to online))
    private val entries = MutableStateFlow(emptyList<SessionEntry>())
    private val sources = SessionListSources(
        entries = entries,
        lists = lists,
        connections = connections,
        labels = MutableStateFlow(mapOf(1L to "desk")),
        projects = MutableStateFlow(RememberedProjects()),
    )
    private val choices = ListChoices()
    private val removed = MutableStateFlow<Map<SessionRef, PendingRemoval>>(emptyMap())
    private val accepted = MutableStateFlow(emptySet<Long>())
    private val organise =
        OrganiseSources(choices, flowOf(SessionMarks()), flowOf(ListView()), flowOf(emptySet()), removed, accepted)

    @Test
    fun aConnectedComputerWithItsListNeedsNoNotice() {
        assertNull(troubleOf(online, null))
        assertNull(troubleOf(online, SessionListError.Transport(HostError.NotConnected)))
        assertNull(troubleOf(online, SessionListError.Transport(HostError.Rejected("channel limit reached"))))
    }

    @Test
    fun everyOtherConnectionSaysWhatIsWrong() {
        assertEquals(ComputerTrouble.Connecting, troubleOf(ConnectionState.Connecting, null))
        assertEquals(ComputerTrouble.Reconnecting(3), troubleOf(ConnectionState.Reconnecting(3, 9), null))
        assertEquals(ComputerTrouble.Offline(null), troubleOf(ConnectionState.Idle, SessionListError.CommandNotFound))
        assertEquals(ComputerTrouble.Offline(null), troubleOf(null, null))
        val refused = ConnectionState.Offline(OfflineReason.SignInRefused)
        assertEquals(ComputerTrouble.Offline(OfflineReason.SignInRefused), troubleOf(refused, null))
        val noCommand = troubleOf(online, SessionListError.CommandNotFound)
        assertEquals(ComputerTrouble.NoList(ListProblem.NoCommand), noCommand)
    }

    @Test
    fun everyFailedListHasItsOwnProblem() {
        val problems = mapOf(
            SessionListError.CommandNotFound to ListProblem.NoCommand,
            SessionListError.CommandFailed(2, "no") to ListProblem.CommandFailed(2, "no"),
            SessionListError.UnexpectedOutput to ListProblem.NotAList,
            SessionListError.Transport(HostError.TimedOut) to ListProblem.TooSlow,
            SessionListError.Transport(HostError.Failed("x")) to ListProblem.NotAList,
        )
        problems.forEach { (error, problem) -> assertEquals(ComputerTrouble.NoList(problem), troubleOf(online, error)) }
    }

    @Test
    fun nothingIsCalledEmptyBeforeAListIsKnown() = runTest {
        val model = SessionListModel(sources, organise) { 5 }
        assertNull(model.state.first().sections)
        lists.value = mapOf(1L to ComputerSessions(1, rows = emptyList()))
        assertEquals(emptyList(), model.state.first().sections)
        lists.value = emptyMap()
        assertEquals(0, model.state.first().computerCount)
    }

    @Test
    fun aComputerWithoutBackgroundSessionsIsExplainedAndNoProblem() = runTest {
        val off = ComputerSessions(1, rows = emptyList(), backgroundOff = BackgroundOff.Setting)
        lists.value = mapOf(1L to off)
        val model = SessionListModel(sources, organise) { 5 }
        val expected = BackgroundNotice(1, "desk", BackgroundOff.Setting, isAccepted = false)
        assertEquals(listOf(expected) to emptyList(), model.state.first().let { it.background to it.notices })
        accepted.value = setOf(1)
        assertEquals(listOf(expected.copy(isAccepted = true)), model.state.first().background)
        lists.value = mapOf(1L to off.copy(backgroundOff = null))
        assertEquals(emptyList(), model.state.first().background)
    }

    @Test
    fun aRemovalCountsDownAndHidesItsSession() = runTest {
        val id = checkNotNull(SessionId.parse("a").getOrNull())
        val entry = SessionEntry(SessionRef(1, id), "desk", SessionRow(sessionId = "a", cwd = "/w"))
        entries.value = listOf(entry)
        lists.value = mapOf(1L to ComputerSessions(1, rows = listOf(entry.row)))
        val model = SessionListModel(sources, organise) { currentTime }
        assertEquals(1, model.state.first().sections?.size)
        assertNull(model.removals.first())
        val seen = mutableListOf<RemovalsUi?>()
        backgroundScope.launch { model.removals.toList(seen) }
        removed.value = mapOf(entry.ref to PendingRemoval(entry, endsAtMillis = 60_000))
        advanceTimeBy(1_001)
        assertEquals(listOf<Long?>(60, 59), seen.takeLast(2).map { it?.secondsLeft })
        assertEquals(emptyList(), model.state.first().sections)
        assertEquals(emptyList(), model.stateOf(ProjectRef(1, "/w")).first().sections)
    }

    @Test
    fun agesMoveOnEveryMinuteAndANoticeNamesItsComputer() = runTest {
        connections.value = mapOf(1L to ConnectionState.Connecting)
        val seen = mutableListOf<SessionListUi>()
        val model = SessionListModel(sources, organise) { currentTime }
        backgroundScope.launch { model.state.toList(seen) }
        runCurrent()
        assertEquals("desk", seen.last().notices.single().label)
        advanceTimeBy(60_001)
        assertEquals(60_000, seen.last().nowMillis)
        assertEquals(2, seen.size)
    }
}
