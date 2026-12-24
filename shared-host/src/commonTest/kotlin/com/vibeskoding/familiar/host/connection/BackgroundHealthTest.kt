package com.vibeskoding.familiar.host.connection

import com.vibeskoding.familiar.core.connection.BackgroundStop
import com.vibeskoding.familiar.core.connection.StopReason
import com.vibeskoding.familiar.host.data.PhoneState
import com.vibeskoding.familiar.host.fake.InMemoryPhoneState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** US-057.5: the person learns when the background connection was ended for the app, and only then. */
@OptIn(ExperimentalCoroutinesApi::class)
class BackgroundHealthTest {
    private val phone = InMemoryPhoneState()
    private var now = 1_000L
    private var known: ProcessEnd? = null
    private val asked = mutableListOf<Long>()
    private val up = KeepAliveState.Up(BackgroundNotice(listOf("Desk"), emptyList(), ActiveSessions(1)))

    /** One process of the app; a new one starts with a service that is off. */
    private inner class AppProcess(private val test: TestScope, store: PhoneState = phone) {
        val service = MutableStateFlow<KeepAliveState>(KeepAliveState.Off)
        val health = BackgroundHealth(
            store = store,
            ends = {
                asked += it
                known
            },
            clock = { now },
        )
        private val job: Job = test.backgroundScope.launch { health.run(service) }.also { test.runCurrent() }

        fun becomes(state: KeepAliveState, atMillis: Long) {
            now = atMillis
            service.value = state
            test.runCurrent()
        }

        fun dies(atMillis: Long, reason: StopReason) {
            job.cancel()
            test.runCurrent()
            known = ProcessEnd(atMillis, reason)
        }
    }

    @Test
    fun aServiceTheAppEndedItselfLeavesNoTrace() = runTest {
        val first = AppProcess(this)
        first.becomes(up, 2_000)
        first.becomes(KeepAliveState.Stopping, 3_000)
        first.becomes(KeepAliveState.Off, 3_001)
        first.dies(4_000, StopReason.System)
        val second = AppProcess(this)
        assertNull(second.health.unseen.first())
        assertEquals(emptyList(), second.health.stops.first())
        assertEquals(emptyList(), asked)
    }

    @Test
    fun aProcessThatDiedWithTheServiceIsNoticedByTheNext() = runTest {
        val first = AppProcess(this)
        first.becomes(up, 2_000)
        // Another text is no other start.
        first.becomes(up.copy(shown = up.shown.copy(connected = listOf("Laptop"))), 2_500)
        first.dies(5_000, StopReason.System)
        now = 9_000
        val second = AppProcess(this)
        val stop = BackgroundStop(2_000, 5_000, StopReason.System, noticedAtMillis = 9_000)
        assertEquals(listOf(2_000L), asked)
        assertEquals(stop, second.health.unseen.first())
        assertEquals(listOf(stop), second.health.stops.first())

        second.health.putAway()
        assertNull(second.health.unseen.first())
        assertEquals(listOf(stop), second.health.stops.first())
        val third = AppProcess(this)
        assertEquals(listOf(2_000L), asked)
        assertNull(third.health.unseen.first())
    }

    @Test
    fun anEndThePhoneDoesNotKnowIsSaidWithoutATime() = runTest {
        AppProcess(this).becomes(up, 2_000)
        now = 9_000
        val next = AppProcess(this)
        assertEquals(BackgroundStop(2_000, null, StopReason.Unknown, 9_000), next.health.unseen.first())
    }

    @Test
    fun aServiceTheSystemEndedOrRefusedIsRecordedAtOnce() = runTest {
        val app = AppProcess(this)
        app.becomes(up, 2_000)
        app.becomes(KeepAliveState.GivenUp, 3_000)
        assertEquals(BackgroundStop(2_000, 3_000, StopReason.System, 3_000), app.health.unseen.first())
        app.becomes(KeepAliveState.Off, 4_000)
        app.becomes(KeepAliveState.GivenUp, 5_000)
        assertEquals(BackgroundStop(5_000, 5_000, StopReason.System, 5_000), app.health.unseen.first())
        assertEquals(listOf(5_000L, 2_000L), app.health.stops.first().map { it.startedAtMillis })
    }

    @Test
    fun theLogKeepsTheNewestStopsOnly() = runTest {
        val app = AppProcess(this)
        repeat(KEPT_STOPS + 2) { index ->
            app.becomes(KeepAliveState.GivenUp, 10_000L + index)
            app.becomes(KeepAliveState.Off, 10_000L + index)
        }
        val kept = app.health.stops.first().map { it.startedAtMillis }
        assertEquals(KEPT_STOPS, kept.size)
        assertEquals(10_000L + KEPT_STOPS + 1, kept.first())
        assertEquals(10_002L, kept.last())
    }

    @Test
    fun damagedEntriesAreLeftOut() = runTest {
        val damaged = mapOf(
            "background.stop.x" to "1|2|system",
            "background.stop.5" to "1|2",
            "background.stop.6" to "1|late|system",
            "background.stop.7" to "|8|of a later version",
            "background.unseen" to "background.stop.5",
            "background.since" to "yesterday",
            "other" to "1|2|system",
        )
        phone.write("computers", damaged)
        val app = AppProcess(this)
        assertEquals(listOf(BackgroundStop(7, null, StopReason.Unknown, 8)), app.health.stops.first())
        assertNull(app.health.unseen.first())
        assertEquals(emptyList(), asked)
    }

    @Test
    fun everyReasonSurvivesTheStore() =
        assertEquals(StopReason.entries, StopReason.entries.map { StopReason.of(it.key) })
}
