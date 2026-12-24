package com.vibeskoding.familiar.app.presentation.sessions

import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.NewComputer
import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.session.SessionSection
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.computer.AddComputerError
import com.vibeskoding.familiar.host.computer.ComputerRepository
import com.vibeskoding.familiar.host.repository.RepositoryError
import com.vibeskoding.familiar.host.session.SessionListError
import com.vibeskoding.familiar.host.transport.ConnectError
import com.vibeskoding.familiar.host.transport.HostKey
import com.vibeskoding.familiar.host.transport.HostTransport
import com.vibeskoding.familiar.host.transport.ScriptOutput
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private typealias Listing = Outcome<List<SessionRow>, SessionListError>

@OptIn(ExperimentalCoroutinesApi::class)
class SessionWatcherTest {
    private val computer = Computer(1, "Studio", SshAddress("studio", 22, "user"))
    private val key = HostKey("ssh-ed25519", byteArrayOf(1))
    private val rows: Listing = Outcome.Success(listOf(SessionRow(id = "a", kind = "background", state = "working")))
    private val gone: Listing = Outcome.Failure(SessionListError.Transport(HostError.NotConnected))

    private class Identities(var pinned: HostKey?) : ComputerRepository {
        override fun computers(): Flow<Outcome<List<Computer>, RepositoryError>> = flowOf(Outcome.Success(emptyList()))

        override suspend fun add(computer: NewComputer): Outcome<Computer, AddComputerError> =
            Outcome.Failure(AddComputerError.LabelTaken)

        override suspend fun remove(id: Long): Outcome<Unit, RepositoryError> = Outcome.Success(Unit)

        override suspend fun pinnedKey(id: Long): Outcome<HostKey?, RepositoryError> = Outcome.Success(pinned)

        override suspend fun pin(id: Long, key: HostKey): Outcome<Unit, RepositoryError> {
            pinned = key
            return Outcome.Success(Unit)
        }
    }

    private class Link : HostTransport {
        var closed = 0

        override suspend fun run(script: String, timeout: Duration): Outcome<ScriptOutput, HostError> =
            Outcome.Failure(HostError.NotConnected)

        override suspend fun close() {
            closed++
        }
    }

    /** A computer that proves [key]; what it answers can be changed while it is watched. */
    private inner class Fixture(scope: TestScope, pinned: HostKey? = key) {
        val identities = Identities(pinned)
        val links = mutableListOf<Link>()
        val dialled = mutableListOf<HostKey?>()
        var refusal: ConnectError? = null
        var listing: Listing = rows
        var reads = 0

        val watcher = SessionWatcher(
            computer = computer,
            ports = SessionPorts({ _, accepted -> answer(accepted) }, { { read() } }, identities),
            random = Random(1),
            now = { scope.currentTime },
        )

        val link: LinkState get() = watcher.current().link
        val sections get() = watcher.current().listed.sections?.map { it.section }

        private fun answer(accepted: HostKey?): Outcome<HostTransport, ConnectError> {
            dialled += accepted
            val error = refusal ?: ConnectError.UnverifiedIdentity(key).takeIf { accepted == null }
            return if (error == null) Outcome.Success(Link().also { links += it }) else Outcome.Failure(error)
        }

        private fun read(): Listing {
            reads++
            return listing
        }
    }

    private fun watching(pinned: HostKey? = key, test: suspend TestScope.(Fixture) -> Unit) = runTest {
        val fixture = Fixture(this, pinned)
        val job = launch { fixture.watcher.watch() }
        runCurrent()
        test(fixture)
        job.cancelAndJoin()
        assertTrue(fixture.links.all { it.closed == 1 }, "every connection is closed once")
    }

    @Test
    fun theListIsReadAgainAndAgain() = watching { fixture ->
        assertEquals(LinkState.Online, fixture.link)
        assertEquals(listOf(SessionSection.Working), fixture.sections)
        fixture.listing = Outcome.Success(emptyList())
        advanceTimeBy(5.seconds)
        runCurrent()
        assertEquals(emptyList(), fixture.sections)
        assertEquals(5_000L, fixture.watcher.current().listed.readAtMillis)
        assertEquals(1, fixture.links.size)
    }

    @Test
    fun nothingRunsAfterTheScreenIsLeft() = runTest {
        val fixture = Fixture(this)
        val job = launch { fixture.watcher.watch() }
        runCurrent()
        job.cancelAndJoin()
        advanceTimeBy(10.minutes)
        assertEquals(1, fixture.reads)
        assertEquals(1, fixture.links.single().closed)
        assertEquals(listOf(SessionSection.Working), fixture.sections)
    }

    @Test
    fun refreshReadsAtOnce() = watching { fixture ->
        fixture.watcher.nudge()
        runCurrent()
        assertEquals(2, fixture.reads)
    }

    @Test
    fun aNewComputerWaitsUntilTheShownKeyIsTrusted() = watching(pinned = null) { fixture ->
        advanceTimeBy(10.minutes)
        assertEquals(LinkState.NeedsUser(ConnectError.UnverifiedIdentity(key), 0), fixture.link)
        assertEquals(1, fixture.dialled.size)
        fixture.watcher.trustShownIdentity()
        runCurrent()
        assertEquals(listOf(null, key), fixture.dialled)
        assertEquals(LinkState.Online, fixture.link)
    }

    @Test
    fun aChangedIdentityCannotBeTrusted() = runTest {
        val fixture = Fixture(this)
        fixture.refusal = ConnectError.IdentityChanged(key, HostKey("ssh-ed25519", byteArrayOf(2)))
        val job = launch { fixture.watcher.watch() }
        runCurrent()
        fixture.watcher.trustShownIdentity()
        advanceTimeBy(10.minutes)
        assertEquals(key, fixture.identities.pinned)
        assertEquals(1, fixture.dialled.size)
        job.cancelAndJoin()
    }

    @Test
    fun aLostConnectionIsOpenedAgainAndTheListStays() = watching { fixture ->
        fixture.listing = gone
        advanceTimeBy(5.seconds)
        runCurrent()
        assertEquals(LinkState.Retrying(ConnectError.Interrupted, 1), fixture.link)
        assertEquals(listOf(SessionSection.Working), fixture.sections)
        assertEquals(1, fixture.links.single().closed)
        fixture.listing = rows
        advanceTimeBy(1.seconds)
        runCurrent()
        assertEquals(LinkState.Online, fixture.link)
        assertEquals(2, fixture.links.size)
    }

    @Test
    fun anUnreachableComputerIsTriedLessAndLessOften() = runTest {
        val fixture = Fixture(this)
        fixture.refusal = ConnectError.NoRoute
        val job = launch { fixture.watcher.watch() }
        advanceTimeBy(10.minutes)
        assertTrue(fixture.dialled.size in 10..40, "${fixture.dialled.size} attempts in 10 minutes")
        fixture.refusal = null
        fixture.watcher.nudge()
        runCurrent()
        assertEquals(LinkState.Online, fixture.link)
        job.cancelAndJoin()
    }

    @Test
    fun aProblemWithTheCommandKeepsTheConnectionAndTheOldList() = watching { fixture ->
        fixture.listing = Outcome.Failure(SessionListError.CommandNotFound)
        advanceTimeBy(5.seconds)
        runCurrent()
        assertEquals(SessionListError.CommandNotFound, fixture.watcher.current().listed.problem)
        assertEquals(0L, fixture.watcher.current().listed.readAtMillis)
        assertEquals(LinkState.Online, fixture.link)
        fixture.listing = rows
        advanceTimeBy(15.seconds)
        runCurrent()
        assertNull(fixture.watcher.current().listed.problem)
        assertEquals(1, fixture.links.size)
    }
}
