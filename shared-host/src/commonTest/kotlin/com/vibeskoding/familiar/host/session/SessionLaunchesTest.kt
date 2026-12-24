package com.vibeskoding.familiar.host.session

import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.connection.HostLink
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class SessionLaunchesTest {
    /** Gives [link], or no connection while it is null. */
    private class Connections(private val link: HostLink?) : HostConnections {
        override fun states(): Flow<Map<Long, ConnectionState>> = emptyFlow()

        override suspend fun link(computerId: Long): Outcome<HostLink, HostError> =
            link?.let { Outcome.Success(it) } ?: Outcome.Failure(HostError.NotConnected)

        override suspend fun retry(computerId: Long) = Unit

        override suspend fun disconnect(computerId: Long) = Unit
    }

    private val session = SessionRef(1, checkNotNull(SessionId.parse("a").getOrNull()))
    private val row = SessionRow(sessionId = "a")
    private val answers = Channel<Outcome<Unit, WakeError>>(Channel.UNLIMITED)
    private var launchCount = 0

    private fun TestScope.launches(link: HostLink? = UnusedLink) = SessionLaunches(
        connections = Connections(link),
        launcher = { _, _ ->
            launchCount++
            answers.receive()
        },
        scope = backgroundScope,
    )

    @Test
    fun twoCallersShareOneLaunchEvenWhenTheFirstIsCancelled() = runTest {
        val launches = launches()
        val first = backgroundScope.async { launches.wake(session, row) }
        runCurrent()
        val second = backgroundScope.async { launches.wake(session, row) }
        runCurrent()
        first.cancel()
        answers.send(Outcome.Success(Unit))
        assertEquals(Outcome.Success(session), second.await())
        assertEquals(1, launchCount)
    }

    @Test
    fun aFinishedOrFailedLaunchDoesNotStandInTheWayOfTheNext() = runTest {
        val launches = launches()
        answers.send(Outcome.Failure(WakeError.FolderGone))
        assertEquals(Outcome.Failure(WakeError.FolderGone), launches.wake(session, row))
        answers.send(Outcome.Success(Unit))
        assertEquals(Outcome.Success(session), launches.wake(session, row))
        assertEquals(2, launchCount)
    }

    @Test
    fun aSessionThatWasCopiedIsNeverLaunchedAgain() = runTest {
        val launches = launches()
        val copied = Outcome.Failure(WakeError.Copied(isRemoved = true))
        answers.send(copied)
        repeat(2) { assertEquals(copied, launches.wake(session, row)) }
        assertEquals(1, launchCount)
    }

    @Test
    fun nothingIsLaunchedWithoutAConnection() = runTest {
        val expected = Outcome.Failure(WakeError.Host(HostError.NotConnected))
        assertEquals(expected, launches(link = null).wake(session, row))
        assertEquals(0, launchCount)
    }
}
