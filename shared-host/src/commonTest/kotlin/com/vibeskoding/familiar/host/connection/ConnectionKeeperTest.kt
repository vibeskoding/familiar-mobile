package com.vibeskoding.familiar.host.connection

import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.settings.BackgroundConnection
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.transport.ConnectError
import com.vibeskoding.familiar.host.transport.HostKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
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
import kotlin.test.assertNotNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val DESK = 1L
private const val LAPTOP = 2L

/** US-057.2 and TE-95: which connections stay while the app is in the background, and for how long. */
@OptIn(ExperimentalCoroutinesApi::class)
class ConnectionKeeperTest {
    private val connector = FakeConnector()
    private val networks = FakeNetwork("wifi")
    private val onScreen = MutableStateFlow(true)
    private val policy = MutableStateFlow(BackgroundConnection.WhileWorking)
    private val sessions = MutableStateFlow(emptyList<SessionEntry>())
    private var sessionSource: Flow<List<SessionEntry>> = sessions
    private val working = SessionRow(kind = "background", state = "working", status = "busy", pid = 7)
    private val waiting = SessionRow(kind = "background", state = "working", status = "waiting", pid = 8)
    private val done = SessionRow(kind = "background", state = "done")

    private class Phone(private val test: TestScope, val pool: ConnectionPool, val keeper: ConnectionKeeper) {
        suspend fun state(id: Long): ConnectionState? = pool.states().first()[id]

        fun pass(time: Duration) {
            test.advanceTimeBy(time)
            test.runCurrent()
        }
    }

    /** Both computers are connected and the app is on screen. */
    private suspend fun TestScope.phone(): Phone {
        val saved = listOf(DESK, LAPTOP).map { Computer(it, "Computer $it", SshAddress("host$it", 22, "user")) }
        val runtime = ConnectionRuntime(backgroundScope, now = { currentTime }, random = Random(7))
        val computers = SavedComputers(saved, HostKey("ssh-ed25519", byteArrayOf(1, 2, 3)))
        val pool = ConnectionPool(connector, computers, networks, runtime)
        val keeper = ConnectionKeeper(pool, KeeperInputs(onScreen, policy, sessionSource)) { currentTime }
        backgroundScope.launch { pool.run() }
        backgroundScope.launch { keeper.run() }
        runCurrent()
        saved.forEach { assertNotNull(pool.link(it.id).getOrNull()) }
        return Phone(this, pool, keeper).also { runCurrent() }
    }

    private fun entry(computer: Long, row: SessionRow, number: Int = 0): SessionEntry {
        val id = SessionId.parse("00000000-0000-4000-8000-00000000000$number").getOrNull()
        return SessionEntry(SessionRef(computer, assertNotNull(id)), "Computer $computer", row)
    }

    private fun kept(vararg computers: Pair<Long, ActiveSessions>) = KeptConnections.Only(mapOf(*computers))

    @Test
    fun onScreenNothingIsLetGo() = runTest {
        val phone = phone()
        phone.pass(1.days)
        assertEquals(KeptConnections.All, phone.keeper.kept.value)
        assertIs<ConnectionState.Online>(phone.state(DESK))
    }

    @Test
    fun aQuietComputerGoesTenMinutesAfterTheAppLeftAndNotASecondEarlier() = runTest {
        val phone = phone()
        phone.pass(1.days)
        onScreen.value = false
        phone.pass(10.minutes - 1.seconds)
        assertIs<ConnectionState.Online>(phone.state(DESK))
        phone.pass(1.seconds)
        assertEquals(ConnectionState.Suspended, phone.state(DESK))
        assertEquals(kept(), phone.keeper.kept.value)
    }

    @Test
    fun aComputerWithAWorkingOrWaitingSessionStaysAndIsCounted() = runTest {
        val onDesk = listOf(working, waiting, done).mapIndexed { number, row -> entry(DESK, row, number) }
        sessions.value = onDesk + entry(LAPTOP, done)
        val phone = phone()
        onScreen.value = false
        phone.pass(1.days)
        assertIs<ConnectionState.Online>(phone.state(DESK))
        assertEquals(ConnectionState.Suspended, phone.state(LAPTOP))
        assertEquals(kept(DESK to ActiveSessions(working = 1, waiting = 1)), phone.keeper.kept.value)
    }

    @Test
    fun theTenMinutesStartWhenTheLastSessionFinishesAndANewOneStopsThem() = runTest {
        sessions.value = listOf(entry(DESK, working))
        val phone = phone()
        onScreen.value = false
        phone.pass(60.minutes)
        sessions.value = listOf(entry(DESK, done))
        phone.pass(9.minutes)
        sessions.value = listOf(entry(DESK, waiting))
        phone.pass(60.minutes)
        assertIs<ConnectionState.Online>(phone.state(DESK))
        sessions.value = emptyList()
        phone.pass(10.minutes - 1.seconds)
        assertIs<ConnectionState.Online>(phone.state(DESK))
        phone.pass(1.seconds)
        assertEquals(ConnectionState.Suspended, phone.state(DESK))
    }

    @Test
    fun aComputerThatDisappearsWhileItWorksIsCalledForOneHour() = runTest {
        sessions.value = listOf(entry(DESK, working))
        val phone = phone()
        onScreen.value = false
        phone.pass(5.minutes)
        connector.answer = { Outcome.Failure(ConnectError.TimedOut) }
        connector.linkOf(phone.pool, DESK).breakOff()
        phone.pass(60.minutes - 1.seconds)
        assertIs<ConnectionState.Reconnecting>(phone.state(DESK))
        phone.pass(1.seconds)
        assertIs<ConnectionState.Offline>(phone.state(DESK))
        val calls = connector.dialled.size
        phone.pass(1.days)
        assertEquals(calls, connector.dialled.size)
    }

    @Test
    fun aComputerThatComesBackInTimeStays() = runTest {
        sessions.value = listOf(entry(DESK, working))
        val phone = phone()
        onScreen.value = false
        connector.answer = { Outcome.Failure(ConnectError.TimedOut) }
        connector.linkOf(phone.pool, DESK).breakOff()
        phone.pass(30.minutes)
        connector.answer = null
        phone.pass(1.days)
        assertIs<ConnectionState.Online>(phone.state(DESK))
    }

    @Test
    fun theOtherTwoChoicesNeverWaitAndNeverEnd() = runTest {
        policy.value = BackgroundConnection.OnlyWhileOpen
        sessions.value = listOf(entry(DESK, working))
        val phone = phone()
        onScreen.value = false
        phone.pass(Duration.ZERO)
        assertEquals(ConnectionState.Suspended, phone.state(DESK))

        onScreen.value = true
        phone.pass(Duration.ZERO)
        assertIs<ConnectionState.Online>(phone.state(DESK))
        policy.value = BackgroundConnection.Always
        onScreen.value = false
        phone.pass(7.days)
        assertIs<ConnectionState.Online>(phone.state(LAPTOP))
        val all = kept(DESK to ActiveSessions(working = 1), LAPTOP to ActiveSessions())
        assertEquals(all, phone.keeper.kept.value)
    }

    @Test
    fun aReaderThatRetriesCannotBringAReleasedComputerBackButTheScreenDoes() = runTest {
        policy.value = BackgroundConnection.OnlyWhileOpen
        val phone = phone()
        onScreen.value = false
        phone.pass(Duration.ZERO)
        assertEquals(HostError.NotConnected, phone.pool.link(DESK).errorOrNull())
        assertEquals(ConnectionState.Suspended, phone.state(DESK))
        onScreen.value = true
        phone.pass(Duration.ZERO)
        assertNotNull(phone.pool.link(DESK).getOrNull())
    }

    @Test
    fun aSessionListThatNeverArrivesKeepsNothingOpen() = runTest {
        sessionSource = flow { awaitCancellation() }
        val phone = phone()
        onScreen.value = false
        phone.pass(10.minutes)
        assertEquals(ConnectionState.Suspended, phone.state(DESK))
    }

    @Test
    fun aComputerThePersonDisconnectedIsNeverKept() = runTest {
        policy.value = BackgroundConnection.Always
        sessions.value = listOf(entry(DESK, working))
        val phone = phone()
        phone.pool.disconnect(DESK)
        onScreen.value = false
        phone.pass(1.minutes)
        assertEquals(kept(LAPTOP to ActiveSessions()), phone.keeper.kept.value)
        onScreen.value = true
        phone.pass(1.minutes)
        assertEquals(ConnectionState.Idle, phone.state(DESK))
    }

    @Test
    fun whoEndsTheBackgroundConnectionGetsItBackWithTheScreen() = runTest {
        policy.value = BackgroundConnection.Always
        sessions.value = listOf(entry(DESK, working))
        val phone = phone()
        // On screen there is nothing to end, and it must not count later.
        phone.keeper.endBackground()
        onScreen.value = false
        phone.pass(1.minutes)
        assertIs<ConnectionState.Online>(phone.state(DESK))

        phone.keeper.endBackground()
        phone.pass(Duration.ZERO)
        assertEquals(kept(), phone.keeper.kept.value)
        assertEquals(ConnectionState.Suspended, phone.state(DESK))
        assertEquals(HostError.NotConnected, phone.pool.link(DESK).errorOrNull())

        onScreen.value = true
        phone.pass(Duration.ZERO)
        assertIs<ConnectionState.Online>(phone.state(DESK))
        onScreen.value = false
        phone.pass(1.days)
        assertIs<ConnectionState.Online>(phone.state(DESK))
    }

    /** As a process that Android starts after an update: nothing was ever on screen and nothing is connected. */
    private fun TestScope.restarted(): Phone {
        val saved = listOf(DESK, LAPTOP).map { Computer(it, "Computer $it", SshAddress("host$it", 22, "user")) }
        val runtime = ConnectionRuntime(backgroundScope, now = { currentTime }, random = Random(7))
        val computers = SavedComputers(saved, HostKey("ssh-ed25519", byteArrayOf(1, 2, 3)))
        val pool = ConnectionPool(connector, computers, networks, runtime)
        val keeper = ConnectionKeeper(pool, KeeperInputs(onScreen, policy, sessionSource)) { currentTime }
        onScreen.value = false
        backgroundScope.launch { pool.run() }
        backgroundScope.launch { keeper.run() }
        runCurrent()
        return Phone(this, pool, keeper)
    }

    @Test
    fun aRestartInTheBackgroundConnectsNothingByItself() = runTest {
        val phone = restarted()
        assertEquals(kept(), phone.keeper.kept.value)
        assertEquals(ConnectionState.Idle, phone.state(DESK))
    }

    @Test
    fun afterAnUpdateEveryComputerComesBackAndTheRuleThenLetsTheQuietOnesGo() = runTest {
        sessions.value = listOf(entry(DESK, working))
        val phone = restarted()
        phone.keeper.resume()
        phone.pass(1.seconds)
        assertIs<ConnectionState.Online>(phone.state(DESK))
        assertIs<ConnectionState.Online>(phone.state(LAPTOP))
        phone.pass(10.minutes)
        assertIs<ConnectionState.Online>(phone.state(DESK))
        assertEquals(ConnectionState.Suspended, phone.state(LAPTOP))
        assertEquals(kept(DESK to ActiveSessions(working = 1)), phone.keeper.kept.value)
    }

    @Test
    fun aResumeAsksOnceAndAReleasedComputerStaysReleased() = runTest {
        val phone = restarted()
        phone.keeper.resume()
        phone.pass(10.minutes + 1.seconds)
        assertEquals(ConnectionState.Suspended, phone.state(DESK))
        phone.pass(1.days)
        assertEquals(kept(), phone.keeper.kept.value)
        assertEquals(ConnectionState.Suspended, phone.state(DESK))
    }

    @Test
    fun whoKeepsNothingWhileClosedGetsNothingBackAfterAnUpdate() = runTest {
        policy.value = BackgroundConnection.OnlyWhileOpen
        val phone = restarted()
        phone.keeper.resume()
        phone.pass(1.minutes)
        assertEquals(kept(), phone.keeper.kept.value)
        assertEquals(ConnectionState.Idle, phone.state(DESK))
    }
}
