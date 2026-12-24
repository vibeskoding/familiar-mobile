package com.vibeskoding.familiar.app.terminal

import com.vibeskoding.familiar.app.presentation.terminal.TerminalModel
import com.vibeskoding.familiar.app.presentation.terminal.TerminalPhase
import com.vibeskoding.familiar.app.presentation.terminal.TerminalPorts
import com.vibeskoding.familiar.app.presentation.terminal.TrustStep
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.terminal.TerminalScreen
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.fake.FakeConnections
import com.vibeskoding.familiar.host.fake.FakeSessionDirectory
import com.vibeskoding.familiar.host.terminal.FolderTrust
import com.vibeskoding.familiar.host.terminal.PlaceTerminal
import com.vibeskoding.familiar.host.terminal.TerminalOpener
import com.vibeskoding.familiar.host.terminal.TerminalPlace
import com.vibeskoding.familiar.host.terminal.TerminalSize
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.channels.trySendBlocking
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

private val threads = TestDispatchers()
private const val WAIT_SECONDS = 20L
private val WAIT = WAIT_SECONDS.seconds

/**
 * The state holder, the output filter and the screen with a real `/bin/sh` on a real pseudo-terminal of this machine.
 * The way over SSH is tested with the SSH adapter; the native view needs a device.
 */
class RealShellTest {
    @get:Rule
    val home = TemporaryFolder()

    @Test
    fun aShellIsOpenedUsedAndLeftWithoutAProcess() = runBlocking {
        val shells = Shells(home.root)
        lateinit var display: ScreenDisplay
        val ports = TerminalPorts(shells, FakeConnections(), FakeSessionDirectory(), FakePhone())
        val model = TerminalModel(TerminalPlace.AgentView(1), ports) { events ->
            ScreenDisplay(events, TerminalSize(columns = 60, rows = 12)).also { display = it }
        }
        val running = launch(threads.background) { model.run() }

        // A key typed before the prompt is drawn is echoed in front of it, as on every terminal.
        suspend fun atPrompt(seen: (List<String>) -> Boolean) =
            withTimeout(WAIT) { display.text.first { it.lines().last() == "$" && seen(it.lines()) } }

        suspend fun answer(command: String, wanted: String) {
            display.events.typed("$command\r".encodeToByteArray())
            atPrompt { wanted in it }
        }

        withTimeout(WAIT) { model.ui.first { it.phase == TerminalPhase.Live } }
        atPrompt { true }
        answer("echo $((6 * 7))", "42")
        answer("test -t 0 && stty size", "12 60")
        answer("""printf '\033[31mr\303\251d\033[0m \346\227\245\n'""", "r\u00E9d \u65E5")
        answer("echo ${"$$"} > shell.pid; echo saved", "saved")
        val shell = ProcessHandle.of(File(home.root, "shell.pid").readText().trim().toLong())
        assertTrue(shell.isPresent, "the shell runs while the terminal is open")
        running.cancelAndJoin()
        shell.get().onExit().get(WAIT_SECONDS, TimeUnit.SECONDS)
        assertTrue(shells.started.single().waitFor(WAIT_SECONDS, TimeUnit.SECONDS))
    }

    @Test
    fun aPasswordTypedIntoTheFieldIsNeverOnTheScreen() = runBlocking {
        lateinit var display: ScreenDisplay
        val ports = TerminalPorts(Shells(home.root), FakeConnections(), FakeSessionDirectory(), FakePhone())
        val model = TerminalModel(TerminalPlace.AgentView(1), ports) { events ->
            ScreenDisplay(events).also { display = it }
        }
        val running = launch(threads.background) { model.run() }
        withTimeout(WAIT) { model.ui.first { it.phase == TerminalPhase.Live } }
        // What sudo does: the echo goes off, the question stands without a line end, the echo comes back.
        val ask = """stty -echo; printf 'Password: '; read -r p; stty echo; echo; echo "got ${"$"}{#p}""""
        display.events.typed("$ask\r".encodeToByteArray())
        val prompt = withTimeout(WAIT) { model.ui.mapNotNull { it.openPrompt }.first() }
        model.password.submit(prompt, "canary")
        withTimeout(WAIT) { display.text.first { "got 6" in it.lines() } }
        assertNull(model.ui.value.openPrompt)
        assertFalse("canary" in display.given)
        running.cancelAndJoin()
    }

    @Test
    fun aFolderRunsNothingBeforeThePersonSaysYes() = runBlocking {
        lateinit var display: ScreenDisplay
        val ports = TerminalPorts(Shells(home.root), FakeConnections(), FakeSessionDirectory(), FakePhone())
        val model = TerminalModel(TerminalPlace.AgentView(1), ports) { events ->
            ScreenDisplay(events).also { display = it }
        }
        val running = launch(threads.background) { model.run() }
        withTimeout(WAIT) { model.ui.first { it.phase == TerminalPhase.Live } }
        val clear = """printf '\033[2J\033[H'"""
        val key = "${"$"}key"
        // The program asks, runs the hook of the folder only after a yes, and keeps every key it got.
        File(home.root, "agent").writeText(
            """$clear; echo 'TRUST? (y/n)'; read -r key; echo "$key" > keys; """ +
                """[ "$key" = y ] && touch canary; $clear; echo READY; read -r end""",
        )
        display.events.typed("sh ./agent\r".encodeToByteArray())
        withTimeout(WAIT) { model.ui.first { it.trust == TrustStep.Explain } }
        display.events.typed("y\r".encodeToByteArray())
        model.trust.answer()
        assertFalse(File(home.root, "canary").exists())
        assertFalse(File(home.root, "keys").exists(), "the app opened the question and answered nothing")
        display.events.typed("y\r".encodeToByteArray())
        withTimeout(WAIT) { model.ui.first { it.trust == TrustStep.Accepted } }
        assertTrue(File(home.root, "canary").exists())
        running.cancelAndJoin()
    }

    @Test
    fun aShellThatExitsEndsTheTerminal() = runBlocking {
        val shells = Shells(home.root)
        lateinit var display: ScreenDisplay
        val ports = TerminalPorts(shells, FakeConnections(), FakeSessionDirectory(), FakePhone())
        val model = TerminalModel(TerminalPlace.AgentView(1), ports) {
            ScreenDisplay(it).also { made -> display = made }
        }
        val running = launch(threads.background) { model.run() }
        withTimeout(WAIT) { model.ui.first { it.phase == TerminalPhase.Live } }
        display.events.typed("exit\r".encodeToByteArray())
        withTimeout(WAIT) { model.ui.first { it.phase == TerminalPhase.Ended } }
        running.cancelAndJoin()
    }

    /** Opens shells that see only [home] and a bare `PATH`. */
    private class Shells(private val home: File) : TerminalOpener {
        val started = mutableListOf<Process>()

        override suspend fun open(place: TerminalPlace, size: TerminalSize) = withContext(threads.blocking) {
            check(File("/usr/bin/script").canExecute()) { "this test needs the script program of util-linux" }
            val shell = "stty cols ${size.columns} rows ${size.rows}; exec /bin/sh"
            val process = ProcessBuilder("/usr/bin/script", "-qefc", shell, "/dev/null")
                .directory(home)
                .redirectErrorStream(true)
                .apply {
                    environment().clear()
                    environment() += mapOf("HOME" to home.path, "PATH" to "/usr/bin:/bin", "PS1" to "$ ")
                    environment() += mapOf("SHELL" to "/bin/sh", "LC_ALL" to "C.UTF-8")
                }.start()
            started += process
            Outcome.Success(ShellTerminal(process))
        }
    }

    private class ShellTerminal(private val process: Process) : PlaceTerminal {
        /** A blocked read notices only the end of the process, so leaving ends that first. */
        override val output: Flow<ByteArray> = callbackFlow {
            thread(isDaemon = true) {
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                var count = read(buffer)
                while (count >= 0) {
                    trySendBlocking(buffer.copyOf(count))
                    count = read(buffer)
                }
                close()
            }
            awaitClose { process.destroy() }
        }

        private fun read(buffer: ByteArray): Int = try {
            process.inputStream.read(buffer)
        } catch (closed: IOException) {
            System.err.println("the shell is gone: ${closed.message}")
            -1
        }

        override suspend fun hasEnded(): Boolean = true

        override fun folderTrust(screen: TerminalScreen): FolderTrust = trustOn(screen)

        override fun showsProgram(screen: TerminalScreen): Boolean = showsMoreThanALine(screen)

        override suspend fun isSessionOver(): Boolean = true

        override suspend fun write(bytes: ByteArray): Outcome<Unit, HostError> = withContext(threads.blocking) {
            process.outputStream.write(bytes)
            process.outputStream.flush()
            Outcome.Success(Unit)
        }

        override suspend fun resize(size: TerminalSize): Outcome<Unit, HostError> = Outcome.Success(Unit)

        override suspend fun close() = withContext(threads.blocking) { process.destroy() }
    }
}
