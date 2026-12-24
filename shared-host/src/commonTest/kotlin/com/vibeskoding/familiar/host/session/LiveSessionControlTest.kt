package com.vibeskoding.familiar.host.session

import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.host.fake.FakeConnections
import com.vibeskoding.familiar.host.fake.FakeLink
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

@OptIn(ExperimentalCoroutinesApi::class)
class LiveSessionControlTest {
    private val ids = listOf("0a1b2c3d-0000-4000-8000-000000000001", "0a1b2c3d-0000-4000-8000-000000000002")
        .map { checkNotNull(SessionId.parse(it).getOrNull()) }
    private val entries = ids.map { SessionEntry(SessionRef(1, it), "desk", SessionRow(sessionId = it.value)) }
    private val answer = CompletableDeferred<Outcome<Unit, ChangeError>>()
    private val asked = mutableListOf<String?>()
    private var reads = 0
    private val changer = SessionChanger { _, row, _ ->
        asked += row.sessionId
        answer.await()
    }

    private fun ports(connections: FakeConnections = FakeConnections(mutableMapOf(1L to FakeLink()))) =
        ControlPorts(connections, changer) { reads++ }

    @Test
    fun eachSessionChangesOnceAtATime() = runTest {
        val control = LiveSessionControl(ports(), backgroundScope)
        val first = async { control.change(entries[0], SessionChange.Stop) }
        val second = async { control.change(entries[1], SessionChange.Restart) }
        runCurrent()
        val third: Outcome<Unit, ChangeError> = control.change(entries[0], SessionChange.Dismiss())
        assertEquals(ChangeError.InProgress, assertIs<Outcome.Failure<ChangeError>>(third).error)
        val running = mapOf(entries[0].ref to SessionChange.Stop, entries[1].ref to SessionChange.Restart)
        assertEquals<Map<SessionRef, SessionChange>>(running, control.running.value)
        answer.complete(Outcome.Success(Unit))
        assertIs<Outcome.Success<Unit>>(first.await())
        assertIs<Outcome.Success<Unit>>(second.await())
        assertEquals(emptyMap(), control.running.value)
        assertEquals(2, reads)
        assertEquals<List<String?>>(ids.map { it.value }, asked)
    }

    @Test
    fun aChangeGoesOnWhenItsScreenIsLeft() = runTest {
        val control = LiveSessionControl(ports(), backgroundScope)
        val screen = launch { control.change(entries[0], SessionChange.Stop) }
        runCurrent()
        screen.cancelAndJoin()
        assertEquals(setOf(entries[0].ref), control.running.value.keys)
        answer.complete(Outcome.Failure(ChangeError.NotStopped))
        runCurrent()
        assertEquals(emptyMap(), control.running.value)
    }

    @Test
    fun withoutAConnectionNothingIsAsked() = runTest {
        val control = LiveSessionControl(ports(FakeConnections(mutableMapOf())), backgroundScope)
        val outcome = control.change(entries[0], SessionChange.Stop)
        assertIs<ChangeError.Host>(assertIs<Outcome.Failure<ChangeError>>(outcome).error)
        assertEquals(emptyList(), asked)
        assertEquals(emptyMap(), control.running.value)
    }
}
