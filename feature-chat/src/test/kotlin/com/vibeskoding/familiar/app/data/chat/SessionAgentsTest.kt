package com.vibeskoding.familiar.app.data.chat

import com.vibeskoding.familiar.adapter.cli.CliConversationReader
import com.vibeskoding.familiar.app.support.TestComputer
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.session.TurnState
import com.vibeskoding.familiar.core.transcript.AgentCount
import com.vibeskoding.familiar.core.transcript.AgentFacts
import com.vibeskoding.familiar.core.transcript.AgentId
import com.vibeskoding.familiar.core.transcript.AgentState
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.fake.FakeSessionDirectory
import com.vibeskoding.familiar.host.time.WallClock
import com.vibeskoding.familiar.host.transcript.AgentsNow
import com.vibeskoding.familiar.host.transcript.AgentsReader
import com.vibeskoding.familiar.host.transcript.AgentsSeen
import com.vibeskoding.familiar.host.transcript.ConversationReader
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val START = 1_000_000L

/** The computer's clock is this far before the phone's. */
private const val AHEAD = 60_000L

@OptIn(ExperimentalCoroutinesApi::class)
class SessionAgentsTest {
    private val computer = TestComputer()
    private val updates = MutableSharedFlow<Outcome<AgentsSeen, HostError>>(replay = 1)
    private val turn = MutableStateFlow(TurnState.Unknown)
    private val sessions = FakeSessionDirectory()
    private var following = 0

    private val reader = object : AgentsReader {
        override fun agents(session: SessionRef): Flow<Outcome<AgentsSeen, HostError>> =
            updates.onStart { following++ }.onCompletion { following-- }

        override fun conversation(agent: AgentId): ConversationReader = error("not read")
    }

    private fun TestScope.agents(): SessionAgents {
        val work = UnconfinedTestDispatcher(testScheduler)
        val transcripts = CliConversationReader(computer.connections)
        val sources = AgentSources(LiveConversations({ transcripts }, backgroundScope, work), { turn }, { sessions })
        return SessionAgents({ reader }, sources, WallClock { START + currentTime }, backgroundScope, work)
    }

    private fun hasProcess(hasProcess: Boolean) {
        val row = SessionRow(sessionId = "s1", pid = if (hasProcess) 5L else null)
        sessions.current.value = listOf(SessionEntry(computer.session, "pc", row))
    }

    private fun tell(vararg agents: AgentFacts, atMillis: Long = START + AHEAD) {
        updates.tryEmit(Outcome.Success(AgentsSeen(agents.toList(), atMillis)))
    }

    private val agent = AgentFacts(
        id = checkNotNull(AgentId.parse("a1")),
        callId = "t",
        startedAtMillis = START + AHEAD - 1_000,
        lastAtMillis = START + AHEAD,
    )

    @Test
    fun theAgentsAreWatchedOnceAndNotAtAllWithoutAReader() = runTest {
        val agents = agents()
        assertEquals(0, following)
        val first = launch(UnconfinedTestDispatcher(testScheduler)) { agents.of(computer.session).collect { } }
        val second = launch(UnconfinedTestDispatcher(testScheduler)) { agents.of(computer.session).collect { } }
        assertEquals(1, following)
        first.cancel()
        second.cancel()
        advanceTimeBy(6.seconds)
        assertEquals(0, following)
    }

    @Test
    fun aSilentAgentStopsLookingBusyWithoutNewsFromTheComputer() = runTest {
        hasProcess(true)
        val seen = mutableListOf<AgentsNow>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            agents().of(computer.session).collect { seen += it }
        }
        assertEquals(AgentsNow.Loading, seen.last())
        tell(agent)
        fun known() = assertIs<AgentsNow.Known>(seen.last())
        assertEquals(AHEAD to AgentState.Running, known().aheadMillis to known().runs.single().state)
        advanceTimeBy(3.minutes)
        assertEquals(AgentState.NoResult, known().runs.single().state)
        updates.tryEmit(Outcome.Failure(HostError.TimedOut))
        assertEquals(HostError.TimedOut to 1, known().problem to known().runs.size)
    }

    @Test
    fun anAgentOfTheTurnRunsWhileTheTurnDoes() = runTest {
        hasProcess(true)
        computer.connect()
        val call = """{"type":"tool_use","id":"t","name":"Agent","input":{}}"""
        computer.write("""{"type":"assistant","message":{"content":[$call]}}""")
        val seen = mutableListOf<AgentsNow>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            agents().of(computer.session).collect { seen += it }
        }
        tell(agent.copy(lastAtMillis = 0L))
        fun state() = assertIs<AgentsNow.Known>(seen.last()).runs.single().state
        assertEquals(AgentState.NoResult, state())
        for (busy in listOf(TurnState.Working, TurnState.WaitingForPerson)) {
            turn.value = busy
            assertEquals(AgentState.Running, state())
        }
        turn.value = TurnState.Idle
        assertEquals(AgentState.NoResult, state())
        turn.value = TurnState.Working
        hasProcess(false)
        assertEquals(AgentState.NoResult, state())
    }

    @Test
    fun theCountIsKnownOnceTheComputerSaidIt() = runTest {
        hasProcess(true)
        val agents = agents()
        val work = UnconfinedTestDispatcher(testScheduler)
        val transcripts = CliConversationReader(computer.connections)
        val conversations = LiveConversations({ transcripts }, backgroundScope, work)
        val activity = ConversationActivity(conversations, { agents }) { sessions }
        val seen = mutableListOf<AgentCount?>()
        backgroundScope.launch(work) { activity.agents(computer.session).collect { seen += it } }
        tell()
        tell(agent)
        assertEquals(listOf(null, AgentCount(0, 0), AgentCount(1, 1)), seen)
    }
}
