package com.vibeskoding.familiar.host.connection

import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.connection.OfflineReason
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.repository.RepositoryError
import com.vibeskoding.familiar.host.transport.ConnectError
import com.vibeskoding.familiar.host.transport.HostKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

private const val DESK = 1L
private const val LAPTOP = 2L

@OptIn(ExperimentalCoroutinesApi::class)
class ConnectionPoolTest {
    private val key = HostKey("ssh-ed25519", byteArrayOf(1, 2, 3))
    private val desk = Computer(DESK, "Desk", SshAddress("desk", 22, "user"))
    private val laptop = Computer(LAPTOP, "Laptop", SshAddress("laptop", 22, "user"))
    private val computers = SavedComputers(listOf(desk, laptop), key)
    private val networks = FakeNetwork("wifi")
    private val connector = FakeConnector()

    private fun TestScope.pool(): ConnectionPool {
        val runtime = ConnectionRuntime(backgroundScope, now = { currentTime }, random = Random(7))
        val pool = ConnectionPool(connector, computers, networks, runtime)
        backgroundScope.launch { pool.run() }
        runCurrent()
        return pool
    }

    private suspend fun ConnectionPool.stateOf(id: Long) = states().first()[id]

    @Test
    fun nothingConnectsBeforeItIsAskedFor() = runTest {
        val pool = pool()
        assertEquals(mapOf(DESK to ConnectionState.Idle, LAPTOP to ConnectionState.Idle), pool.states().first())
        assertTrue(connector.dialled.isEmpty())
    }

    @Test
    fun askingTwiceAtOnceOpensOneConnectionWithThePinnedKey() = runTest {
        val pool = pool()
        val links = List(2) { pool.link(DESK).getOrNull() }
        assertSame<Any?>(links[0], links[1])
        assertEquals(listOf<Pair<SshAddress, HostKey?>>(desk.address to key), connector.dialled)
        assertIs<ConnectionState.Online>(pool.stateOf(DESK))
        assertEquals(ConnectionState.Idle, pool.stateOf(LAPTOP))
    }

    @Test
    fun anUnknownComputerIsNotConnected() = runTest {
        assertEquals(HostError.NotConnected, pool().link(99).errorOrNull())
    }

    @Test
    fun aBrokenLinkIsReplacedAfterOneSecondAndClosed() = runTest {
        val pool = pool()
        val first = connector.linkOf(pool, DESK)
        first.breakOff()
        runCurrent()
        assertEquals(ConnectionState.Reconnecting(1, currentTime + 1000), pool.stateOf(DESK))
        assertTrue(first.closed)

        advanceTimeBy(1001)
        val second = pool.link(DESK).getOrNull()
        assertNotSame<Any?>(first, second)
        assertIs<ConnectionState.Online>(pool.stateOf(DESK))
    }

    @Test
    fun failuresCountUpAndNeverStopByThemselves() = runTest {
        connector.answer = { Outcome.Failure(ConnectError.TimedOut) }
        val pool = pool()
        assertEquals(HostError.NotConnected, pool.link(DESK).errorOrNull())
        advanceTimeBy(3_600_000)
        val state = assertIs<ConnectionState.Reconnecting>(pool.stateOf(DESK))
        assertTrue(state.attempt >= 60, "attempts ${state.attempt}")
        assertEquals(mapOf<Long, ConnectError>(DESK to ConnectError.TimedOut), pool.problems().first())
    }

    @Test
    fun whatOnlyThePersonCanSolveStopsTheTries() = runTest {
        val causes = mapOf(
            ConnectError.SignInRefused to OfflineReason.SignInRefused,
            ConnectError.PhoneKeyUnavailable to OfflineReason.SignInRefused,
            ConnectError.UnverifiedIdentity(key) to OfflineReason.IdentityNotTrusted,
            ConnectError.IdentityChanged(key, HostKey("ssh-ed25519", byteArrayOf(9))) to
                OfflineReason.IdentityNotTrusted,
            ConnectError.NoSafeAlgorithm("old") to OfflineReason.Incompatible,
        )
        val pool = pool()
        causes.forEach { (cause, reason) ->
            connector.answer = { Outcome.Failure(cause) }
            pool.retry(DESK)
            runCurrent()
            assertEquals(ConnectionState.Offline(reason), pool.stateOf(DESK))
        }
        val tries = connector.dialled.size
        advanceTimeBy(600_000)
        assertEquals(HostError.NotConnected, pool.link(DESK).errorOrNull())
        assertEquals(tries, connector.dialled.size)
    }

    @Test
    fun retryDialsAtOnceAndLeavesALiveLinkAlone() = runTest {
        connector.answer = { Outcome.Failure(ConnectError.Refused) }
        val pool = pool()
        backgroundScope.launch { pool.link(DESK) }
        runCurrent()
        connector.answer = null
        pool.retry(DESK)
        runCurrent()
        assertIs<ConnectionState.Online>(pool.stateOf(DESK))
        assertEquals(emptyMap(), pool.problems().first())

        val tries = connector.dialled.size
        pool.retry(DESK)
        runCurrent()
        assertEquals(tries, connector.dialled.size)
    }

    @Test
    fun aNewNetworkReplacesADeadLinkAndKeepsAnAnsweringOne() = runTest {
        val pool = pool()
        val dead = connector.linkOf(pool, DESK).apply { answering = false }
        val alive = connector.linkOf(pool, LAPTOP)
        networks.id.value = "mobile"
        runCurrent()
        assertTrue(dead.closed)
        assertNotSame<Any?>(dead, pool.link(DESK).getOrNull())
        assertSame<Any?>(alive, pool.link(LAPTOP).getOrNull())
    }

    @Test
    fun withoutANetworkNothingIsTriedUntilOneIsBack() = runTest {
        val pool = pool()
        val link = connector.linkOf(pool, DESK)
        networks.id.value = null
        runCurrent()
        assertTrue(link.closed)
        assertEquals(ConnectionState.Offline(OfflineReason.NoNetwork), pool.stateOf(DESK))
        val tries = connector.dialled.size
        advanceTimeBy(600_000)
        assertEquals(tries, connector.dialled.size)

        networks.id.value = "mobile"
        runCurrent()
        assertIs<ConnectionState.Online>(pool.stateOf(DESK))
        assertEquals(ConnectionState.Idle, pool.stateOf(LAPTOP))
    }

    @Test
    fun disconnectClosesUntilSomethingAsksAgain() = runTest {
        val pool = pool()
        val link = connector.linkOf(pool, DESK)
        pool.disconnect(DESK)
        assertTrue(link.closed)
        assertEquals(ConnectionState.Idle, pool.stateOf(DESK))
        advanceTimeBy(600_000)
        assertEquals(1, connector.dialled.size)
        assertIs<Outcome.Success<HostLink>>(pool.link(DESK))
    }

    @Test
    fun onlyWatchedComputersStayInTheBackgroundAndTheOthersComeBack() = runTest {
        val pool = pool()
        val released = connector.linkOf(pool, DESK)
        val watched = connector.linkOf(pool, LAPTOP)
        pool.keepOnly(setOf(LAPTOP))
        assertTrue(released.closed)
        assertEquals(ConnectionState.Suspended, pool.stateOf(DESK))
        assertSame<Any?>(watched, pool.link(LAPTOP).getOrNull())

        pool.wake()
        runCurrent()
        assertIs<ConnectionState.Online>(pool.stateOf(DESK))
    }

    @Test
    fun aRemovedComputerIsClosedAndAMovedOneDialsItsNewAddress() = runTest {
        val pool = pool()
        val links = listOf(DESK, LAPTOP).map { connector.linkOf(pool, it) }
        val moved = laptop.copy(address = SshAddress("laptop.lan", 22, "user"))
        computers.saved.value = listOf(moved)
        runCurrent()
        assertTrue(links.all { it.closed })
        assertEquals(mapOf<Long, ConnectionState>(LAPTOP to ConnectionState.Idle), pool.states().first())
        pool.link(LAPTOP)
        assertEquals(moved.address, connector.dialled.last().first)
    }

    @Test
    fun aRenamedComputerKeepsItsConnection() = runTest {
        val pool = pool()
        val link = connector.linkOf(pool, DESK)
        computers.saved.value = listOf(desk.copy(label = "Office"), laptop)
        runCurrent()
        assertSame<Any?>(link, pool.link(DESK).getOrNull())
    }

    @Test
    fun aCorruptPinnedKeyIsNoKeyAndAFailingStoreDialsNothing() = runTest {
        computers.pinned = Outcome.Failure(RepositoryError.Corrupt("bad"))
        connector.answer = { Outcome.Failure(ConnectError.UnverifiedIdentity(key)) }
        val pool = pool()
        pool.link(DESK)
        assertNull(connector.dialled.single().second)
        assertEquals(ConnectionState.Offline(OfflineReason.IdentityNotTrusted), pool.stateOf(DESK))

        computers.pinned = Outcome.Failure(RepositoryError.Unavailable("locked"))
        pool.retry(DESK)
        runCurrent()
        assertEquals(1, connector.dialled.size)
    }
}
