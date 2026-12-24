package com.vibeskoding.familiar.app.adapter.ssh

import com.vibeskoding.familiar.adapter.cli.CliSessionSource
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.session.SessionListError
import com.vibeskoding.familiar.host.transport.HostTransport
import com.vibeskoding.familiar.host.transport.ScriptOutput
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class SshjTransportTest {
    @TempDir
    lateinit var home: Path

    private val phone = ecKey()
    private val hostKey = ecKey()

    private fun connector(io: CoroutineDispatcher = Dispatchers.IO) = SshjConnector({ Outcome.Success(phone) }, io)

    private fun <T> connected(work: suspend (TestComputer, HostTransport) -> T): T =
        TestComputer(home, listOf(hostKey), phone).use { computer ->
            runBlocking {
                val opened = connector().connect(computer.address, hostKey.asHostKey())
                val transport = assertIs<Outcome.Success<HostTransport>>(opened).value
                try {
                    work(computer, transport)
                } finally {
                    transport.close()
                }
            }
        }

    private fun run(script: String, timeout: Duration = 1.minutes) =
        connected { _, transport -> transport.run(script, timeout) }

    @Test
    fun aScriptReturnsItsOutputAndExitCode() {
        val script = "printf '%s' \"it's \u00fc \uD83D\uDC4B\"; echo oops >&2; exit 3"
        assertEquals(Outcome.Success(ScriptOutput(3, "it's \u00fc \uD83D\uDC4B", "oops\n")), run(script))
    }

    @Test
    fun aScriptGetsNoInputAndTheRunMarker() {
        assertEquals("0 1\n", run("echo \"$(wc -c | tr -d ' ') \$FAMILIAR_RUN\"").getOrNull()?.stdout)
    }

    @Test
    fun oneConnectionRunsManyScripts() = connected { _, transport ->
        repeat(12) { assertEquals("$it", transport.run("printf $it", 1.minutes).getOrNull()?.stdout) }
    }

    @Test
    fun aLateScriptIsEndedOnTheComputer() {
        assertEquals(HostError.TimedOut, run("echo \$\$ > pid; sleep 300", 1.seconds).errorOrNull())
        assertGone()
    }

    @Test
    fun leavingEndsTheScriptOnTheComputer() = connected { _, transport ->
        coroutineScope {
            val job = launch { transport.run("echo \$\$ > part; mv part pid; sleep 300 & sleep 300", 5.minutes) }
            awaitFile("pid")
            job.cancelAndJoin()
        }
        assertGone()
    }

    private suspend fun awaitFile(name: String) =
        withTimeout(20.seconds) { while (!Files.exists(home.resolve(name))) delay(20) }

    /** The script wrote its own process id; neither it nor a child of it is left. */
    private fun assertGone() {
        val pid = Files.readString(home.resolve("pid")).trim().toLong()
        ProcessHandle.of(pid).ifPresent { it.onExit().get(20, TimeUnit.SECONDS) }
        val children = ProcessHandle.allProcesses().filter { it.parent().map(ProcessHandle::pid).orElse(-1L) == pid }
        assertEquals(0L, children.count())
    }

    @Test
    fun outputWithoutEndIsRefused() {
        assertIs<HostError.Rejected>(run("yes").errorOrNull())
        assertEquals(4_000_000, run("yes | head -c 4000000").getOrNull()?.stdout?.length)
    }

    @Test
    fun errorsWithoutEndAreRefusedAsWell() {
        assertIs<HostError.Rejected>(run("yes >&2", 20.seconds).errorOrNull())
        assertIs<HostError.Rejected>(run("yes & yes >&2", 20.seconds).errorOrNull())
    }

    @Test
    fun aLostConnectionIsReported() = connected { computer, transport ->
        computer.close()
        assertEquals(HostError.NotConnected, transport.run("echo", 1.minutes).errorOrNull())
    }

    @Test
    fun aConnectionLostWhileAScriptRunsIsReported() = connected { computer, transport ->
        coroutineScope {
            val answer = async { transport.run("echo > started; sleep 300", 5.minutes) }
            awaitFile("started")
            computer.close()
            assertEquals(HostError.NotConnected, answer.await().errorOrNull())
        }
    }

    @Test
    fun aClosedTransportRunsNothing() = connected { _, transport ->
        transport.close()
        assertEquals(HostError.NotConnected, transport.run("echo", 1.minutes).errorOrNull())
    }

    private fun list(prepare: (TestComputer) -> Unit) = connected { computer, transport ->
        prepare(computer)
        CliSessionSource(transport).list()
    }

    private val rows = """echo '[{"id":"a1","name":"fix it"}]'"""
    private val listing = """[ "$*" = 'agents --json --all' ] || exit 9; $rows"""

    @Test
    fun theCommandIsFoundInAnInstallFolderAndNothingIsWritten() {
        val listed = list { it.install(".local/bin", listing) }.getOrNull()
        assertEquals(listOf("fix it"), listed?.map { it.name })
        assertEquals(listOf(".local"), home.toFile().list()?.toList())
    }

    @Test
    fun theCommandIsFoundThroughANoisyLoginShell() {
        val listed = list {
            it.install("my tools", listing)
            val profile = """echo Welcome; PATH="${'$'}HOME/my tools:${'$'}PATH"; export PATH"""
            Files.writeString(home.resolve(".profile"), profile)
        }.getOrNull()
        assertEquals(listOf("a1"), listed?.map { it.id })
    }

    @Test
    fun aHelperBesideTheCommandIsOnItsPath() {
        val listed = list {
            it.install(".npm-global/bin", "print-rows")
            it.install(".npm-global/bin", rows, name = "print-rows")
        }.getOrNull()
        assertEquals(1, listed?.size)
    }

    @Test
    fun aComputerWithoutTheCommandSaysSo() =
        assertEquals(SessionListError.CommandNotFound, list { it.install("elsewhere", listing) }.errorOrNull())

    @Test
    fun aRelativeEntryOfThePathIsNotUsed() {
        val listed = list {
            it.install("bin", listing)
            Files.writeString(home.resolve(".profile"), """PATH="bin:${'$'}PATH"; export PATH""")
        }
        assertEquals(SessionListError.CommandNotFound, listed.errorOrNull())
    }

    @Test
    fun anUnexpectedAnswerIsAnError() {
        val hello = list { it.install(".local/bin", "echo hello") }
        assertEquals(SessionListError.UnexpectedOutput, hello.errorOrNull())
        val old = list { it.install(".local/bin", "echo unknown command \$1 >&2; exit 2") }
        assertEquals(SessionListError.CommandFailed(2, "unknown command agents"), old.errorOrNull())
    }
}
