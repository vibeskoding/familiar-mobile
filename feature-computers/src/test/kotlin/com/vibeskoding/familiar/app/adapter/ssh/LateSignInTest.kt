package com.vibeskoding.familiar.app.adapter.ssh

import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.computer.KeySignInProbe
import com.vibeskoding.familiar.host.fake.FakeComputers
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

private const val HOLD_SECONDS = 20L

/** US-009.2: a computer that answers the sign-in too late has not refused the key. */
class LateSignInTest {
    @TempDir
    lateinit var home: Path

    private val phone = ecKey()
    private val hostKey = ecKey()

    @Test
    fun aKeyThatIsAcceptedTooLateIsNotReportedAsGone() {
        // The server holds its answer until the phone has given up, and would then have said yes.
        val givenUp = CountDownLatch(1)
        val computer = TestComputer(home, listOf(hostKey), phone, { server ->
            server.setPublickeyAuthenticator { _, _, _ -> givenUp.await(HOLD_SECONDS, TimeUnit.SECONDS) }
        })
        computer.use {
            val saved = FakeComputers(Computer(1, "desk", it.address))
            saved.pinned[1] = hostKey.asHostKey()
            val limits = ConnectLimits(answer = 1.seconds)
            val connector = connector(limits)
            val still = runBlocking { KeySignInProbe(saved, connector).stillSignsIn(1) }
            givenUp.countDown()

            assertEquals(null, still)
        }
    }

    private fun connector(limits: ConnectLimits, io: CoroutineDispatcher = Dispatchers.IO) =
        SshjConnector({ Outcome.Success(phone) }, io, limits)
}
