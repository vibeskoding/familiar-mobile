package com.vibeskoding.familiar.host.session

import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.fake.FakeConnections
import com.vibeskoding.familiar.host.fake.FakeLink
import com.vibeskoding.familiar.host.fake.FakePromptDesk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@OptIn(ExperimentalCoroutinesApi::class)
class NewSessionsTest {
    private val request = StartRequest(computerId = 1, folder = "/w", prompt = "do it")
    private val id = assertNotNull(SessionId.parse("0a1b2c3d-0000-4000-8000-000000000001").getOrNull())
    private val session = SessionRef(1, id)
    private val connections = FakeConnections(mutableMapOf(1L to FakeLink()))
    private val prompts = FakePromptDesk()
    private var reads = 0
    private val asked = mutableListOf<StartRequest>()
    private val answer = CompletableDeferred<Outcome<StartedSession, StartError>>()
    private val starter = SessionStarter { _, wanted ->
        asked += wanted
        answer.await()
    }

    private fun TestScope.sessions() =
        NewSessions(NewSessionPorts(connections, starter, { reads++ }) { prompts }, backgroundScope)

    @Test
    fun oneTapStartsOneSession() = runTest {
        val sessions = sessions()
        sessions.start(request)
        runCurrent()
        assertEquals(NewSessionState.Starting(request), sessions.state.value)
        sessions.start(request)
        sessions.cancel()
        answer.complete(Outcome.Success(StartedSession(id, rest = "")))
        runCurrent()
        assertEquals(NewSessionState.Started(session), sessions.state.value)
        assertEquals(listOf(request), asked)
        assertEquals(1, reads)
        assertEquals(emptyList(), prompts.outgoing(session).first())
        sessions.finish()
        assertEquals(NewSessionState.Idle, sessions.state.value)
    }

    @Test
    fun theRestOfALongPromptFollowsAsAMessage() = runTest {
        answer.complete(Outcome.Success(StartedSession(id, rest = " and the rest\n")))
        sessions().start(request)
        runCurrent()
        assertEquals(listOf(" and the rest\n"), prompts.outgoing(session).first().map { it.text })
    }

    @Test
    fun aPromptIsHeldUntilTheComputerIsConnected() = runTest {
        connections.links.clear()
        val sessions = sessions()
        sessions.start(request)
        runCurrent()
        assertEquals(NewSessionState.Waiting(request), sessions.state.value)
        connections.links[1] = FakeLink()
        connections.current.value = mapOf(1L to ConnectionState.Online(0))
        runCurrent()
        assertEquals(NewSessionState.Starting(request), sessions.state.value)
        assertEquals(listOf(request), asked)
    }

    @Test
    fun aCancelledStartNeverReachesTheComputer() = runTest {
        connections.links.clear()
        val sessions = sessions()
        sessions.start(request)
        runCurrent()
        sessions.cancel()
        connections.links[1] = FakeLink()
        connections.current.value = mapOf(1L to ConnectionState.Online(0))
        runCurrent()
        assertEquals(NewSessionState.Idle, sessions.state.value)
        assertEquals(emptyList(), asked)
    }

    @Test
    fun aFailureIsKeptAndOnlyThePersonStartsAgain() = runTest {
        answer.complete(Outcome.Failure(StartError.FolderGone))
        val sessions = sessions()
        sessions.start(request)
        runCurrent()
        assertEquals(NewSessionState.Failed(request, StartError.FolderGone), sessions.state.value)
        assertEquals(1, asked.size)
        sessions.start(request)
        runCurrent()
        assertEquals(2, asked.size)
    }
}
