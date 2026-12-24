package com.vibeskoding.familiar.host.connection

import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.connection.OfflineReason
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** US-057.1: the service is up exactly while there is something to say, and is never stopped before it came up. */
@OptIn(ExperimentalCoroutinesApi::class)
class KeepAliveControlTest {
    private class Service : KeepAliveService {
        override val running = MutableStateFlow(false)
        val calls = mutableListOf<String>()
        var mayStart = true

        override fun start(notice: BackgroundNotice): Boolean {
            calls += "start ${notice.sessions.working}"
            return mayStart
        }

        override fun update(notice: BackgroundNotice) {
            calls += "update ${notice.sessions.working}"
        }

        override fun stop() {
            calls += "stop"
        }
    }

    private val service = Service()
    private val control = KeepAliveControl(service)
    private val wanted = MutableStateFlow<BackgroundNotice?>(null)

    private fun notice(working: Int) = BackgroundNotice(listOf("Desk"), emptyList(), ActiveSessions(working))

    private fun TestScope.want(notice: BackgroundNotice?) {
        wanted.value = notice
        runCurrent()
    }

    private fun TestScope.up(isUp: Boolean) {
        service.running.value = isUp
        runCurrent()
    }

    private fun controlled(test: TestScope.() -> Unit) = runTest {
        backgroundScope.launch { control.run(wanted) }
        runCurrent()
        test()
    }

    @Test
    fun itStartsUpdatesAndStops() = controlled {
        assertEquals(emptyList(), service.calls)
        want(notice(1))
        up(true)
        want(notice(2))
        assertEquals(KeepAliveState.Up(notice(2)), control.state.value)
        want(null)
        up(false)
        assertEquals(listOf("start 1", "update 2", "stop"), service.calls)
        assertEquals(KeepAliveState.Off, control.state.value)
    }

    @Test
    fun aServiceNoLongerWantedStopsOnlyOnceItIsUp() = controlled {
        want(notice(1))
        want(null)
        assertEquals(listOf("start 1"), service.calls)
        up(true)
        assertEquals(listOf("start 1", "stop"), service.calls)
    }

    @Test
    fun whatChangedBeforeItWasUpIsShownThen() = controlled {
        want(notice(1))
        want(notice(3))
        up(true)
        assertEquals(listOf("start 1", "update 3"), service.calls)
    }

    @Test
    fun aNewWishDuringTheStopStartsItAgainAfterwards() = controlled {
        want(notice(1))
        up(true)
        want(null)
        want(notice(2))
        assertEquals(listOf("start 1", "stop"), service.calls)
        up(false)
        up(true)
        assertEquals(listOf("start 1", "stop", "start 2"), service.calls)
    }

    @Test
    fun aRefusedStartIsNotTriedAgainBeforeTheAppWasOnScreen() = controlled {
        service.mayStart = false
        want(notice(1))
        want(notice(2))
        assertEquals(listOf("start 1"), service.calls)
        service.mayStart = true
        want(null)
        want(notice(3))
        assertEquals(listOf("start 1", "start 3"), service.calls)
    }

    @Test
    fun aServiceTheSystemEndedStaysDownUntilTheAppWasOnScreen() = controlled {
        want(notice(1))
        up(true)
        up(false)
        want(notice(2))
        assertEquals(KeepAliveState.GivenUp, control.state.value)
        assertEquals(listOf("start 1"), service.calls)
        want(null)
        assertEquals(KeepAliveState.Off, control.state.value)
    }
}

/** What the notice says for what is kept. */
class BackgroundNoticeTest {
    private val computers = listOf("Desk", "Laptop", "Server").mapIndexed { index, label ->
        Computer(index + 1L, label, SshAddress("host", 22, "user"))
    }

    @Test
    fun nothingKeptIsNoNotice() {
        assertNull(noticeOf(KeptConnections.All, emptyMap(), computers))
        assertNull(noticeOf(KeptConnections.Only(emptyMap()), emptyMap(), computers))
    }

    @Test
    fun onlyAConnectedComputerIsCalledConnected() {
        val kept = KeptConnections.Only(mapOf(1L to ActiveSessions(1, 2), 2L to ActiveSessions(3, 4)))
        val states = mapOf(
            1L to ConnectionState.Online(0),
            2L to ConnectionState.Offline(OfflineReason.NoNetwork),
            3L to ConnectionState.Online(0),
        )
        val expected = BackgroundNotice(listOf("Desk"), listOf("Laptop"), ActiveSessions(4, 6))
        assertEquals(expected, noticeOf(kept, states, computers))
    }

    @Test
    fun aComputerWithoutAReadableLabelStillHasANotice() {
        val kept = KeptConnections.Only(mapOf(1L to ActiveSessions(1)))
        val expected = BackgroundNotice(emptyList(), emptyList(), ActiveSessions(1))
        assertEquals(expected, noticeOf(kept, emptyMap(), emptyList()))
    }
}
