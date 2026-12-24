package com.vibeskoding.familiar.core.connection

import kotlin.test.Test
import kotlin.test.assertEquals

class ConnectionTransitionTest {
    private val retrying = ConnectionState.Reconnecting(attempt = 2, retryAtMillis = 50)
    private val online = ConnectionState.Online(sinceMillis = 10)
    private val blocked = ConnectionState.Offline(OfflineReason.SignInRefused)
    private val every =
        listOf(ConnectionState.Idle, ConnectionState.Connecting, online, retrying, blocked, ConnectionState.Suspended)

    private fun after(event: ConnectionEvent) = every.map { ConnectionTransition.next(it, event) }

    @Test
    fun aNewAttemptKeepsTheCountOnlyWhileReconnecting() {
        val connecting = ConnectionState.Connecting
        assertEquals(
            listOf(connecting, connecting, connecting, retrying, connecting, connecting),
            after(ConnectionEvent.Dialled),
        )
    }

    @Test
    fun signingInAlwaysGivesOnline() {
        assertEquals(List(every.size) { ConnectionState.Online(77) }, after(ConnectionEvent.SignedIn(77)))
    }

    @Test
    fun aLossCountsOnFromTheFailuresBeforeIt() {
        assertEquals(
            listOf(1, 1, 1, 3, 1, 1).map { ConnectionState.Reconnecting(it, 99) },
            after(ConnectionEvent.Lost(99)),
        )
    }

    @Test
    fun aBlockStopsEveryState() {
        val stopped = ConnectionState.Offline(OfflineReason.NoNetwork)
        assertEquals(List(every.size) { stopped }, after(ConnectionEvent.Blocked(OfflineReason.NoNetwork)))
    }

    @Test
    fun releasingHidesNoFailure() {
        val asleep = ConnectionState.Suspended
        val unreachable = ConnectionState.Offline(OfflineReason.Unreachable)
        assertEquals(
            listOf(ConnectionState.Idle, asleep, asleep, unreachable, blocked, asleep),
            after(ConnectionEvent.Released),
        )
    }

    @Test
    fun closingAlwaysGivesIdle() {
        assertEquals(List(every.size) { ConnectionState.Idle }, after(ConnectionEvent.Closed))
    }
}
