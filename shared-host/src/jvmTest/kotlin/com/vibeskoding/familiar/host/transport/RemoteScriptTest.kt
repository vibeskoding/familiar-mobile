package com.vibeskoding.familiar.host.transport

import com.vibeskoding.familiar.core.result.getOrNull
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds

/**
 * Runs the wrapper in a real shell, as sshd does, and proves that it leaves no process behind however it ends. Looks
 * for leftovers in `/proc`, so it needs Linux.
 */
class RemoteScriptTest {
    private val endless = "echo up; while :; do sleep 1; done"

    /**
     * The shell of one wrapped script. Every process of its group carries [marker], wherever it runs. [channel] passes
     * the input on, because Java closes the input of a shell that has ended, which would end the watchers by itself.
     */
    private class Running(private val channel: Process, val shell: Process, private val marker: String) {
        val firstLine: String? = shell.inputStream.bufferedReader().readLine()

        fun closeInput() = channel.outputStream.close()

        fun processes(): List<ProcessHandle> =
            ProcessHandle.allProcesses().filter { it.isAlive && marker in environmentOf(it) }.toList()

        /** Waits for the end of all of them; the ones still alive after [END_SECONDS] are ended here and returned. */
        fun leftovers(): List<String> {
            val latest = System.nanoTime() + TimeUnit.SECONDS.toNanos(END_SECONDS)
            shell.waitFor(END_SECONDS, TimeUnit.SECONDS)
            var left = processes()
            while (left.isNotEmpty() && System.nanoTime() < latest) {
                left.first().onExit().completeOnTimeout(null, LOOK_AGAIN_MILLIS, TimeUnit.MILLISECONDS).join()
                left = processes()
            }
            val commands = left.map { it.info().commandLine().orElse("?") }
            left.forEach { it.destroyForcibly() }
            closeInput()
            return commands
        }

        /** Empty for a process of another user and for one that has just ended. */
        private fun environmentOf(process: ProcessHandle): List<String> = try {
            Files.readAllBytes(Path.of("/proc/${process.pid()}/environ")).decodeToString().split('\u0000')
        } catch (_: IOException) {
            emptyList()
        }
    }

    private fun newRunId() = Random.nextLong(Long.MAX_VALUE)

    private fun start(script: String, timeout: Duration = 1.days, runId: Long = newRunId()): Running {
        val pipeline = listOf(ProcessBuilder("cat"), ProcessBuilder("/bin/sh", "-s"))
        val (channel, shell) = ProcessBuilder.startPipeline(pipeline)
        val wrapped = assertNotNull(remoteScript(script, runId, timeout).getOrNull())
        channel.outputStream.write(wrapped.encodeToByteArray())
        channel.outputStream.flush()
        return Running(channel, shell, "FAMILIAR_RUN=$runId").also { assertEquals("up", it.firstLine) }
    }

    /** The process group of [process]: the third field after the name, which may itself hold spaces and brackets. */
    private fun groupOf(process: ProcessHandle): Long =
        Files.readString(Path.of("/proc/${process.pid()}/stat")).substringAfterLast(") ").split(' ')[2].toLong()

    /** The number of a group stays taken while a member lives, so a watcher inside it can never reach a stranger. */
    @Test
    fun theWatchersBelongToTheGroupTheyEnd() {
        val running = start("sleep 300 & $endless")
        val groups = running.processes().map(::groupOf).toSet()
        running.closeInput()
        assertEquals(emptyList(), running.leftovers())
        assertEquals(1, groups.size)
        assertNotEquals(groupOf(ProcessHandle.current()), groups.single())
    }

    @Test
    fun aDroppedConnectionLeavesNoWatcherBehind() {
        val running = start(endless)
        running.shell.inputStream.close()
        running.shell.errorStream.close()
        running.closeInput()
        assertEquals(emptyList(), running.leftovers())
    }

    @Test
    fun aKilledShellLeavesNoWatcherBehind() {
        val running = start(endless)
        running.shell.destroyForcibly()
        running.closeInput()
        assertEquals(emptyList(), running.leftovers())
    }

    /** The input stays open here, so nothing but the script itself can end the watchers. */
    @Test
    fun aScriptThatOutlivesItsShellTakesTheWatchersAlong() {
        val running = start("echo up; sleep 1")
        running.shell.destroyForcibly()
        assertEquals(emptyList(), running.leftovers())
    }

    /** A script can end before its watchers have started; some of these runs hit that moment. */
    @Test
    fun aShortScriptLeavesNoWatcherBehind() {
        val sharedId = newRunId()
        val runs = List(SHORT_RUNS) { start("echo up", runId = sharedId).also { run -> run.shell.waitFor() } }
        val left = runs.last().leftovers()
        runs.forEach { it.closeInput() }
        assertEquals(emptyList(), left)
    }

    @Test
    fun aClosedInputEndsTheScript() {
        val running = start(endless)
        running.closeInput()
        assertEquals(emptyList(), running.leftovers())
    }

    @Test
    fun theClockEndsAScriptThatRunsTooLong() {
        val running = start(endless, timeout = 1.seconds)
        assertEquals(emptyList(), running.leftovers())
        assertEquals(ENDED_BY_TERM, running.shell.exitValue())
    }

    @Test
    fun aScriptThatEndsKeepsItsExitCodeAndTakesTheWatchersAlong() {
        val running = start("echo up; sleep 1; exit 3")
        assertEquals(emptyList(), running.leftovers())
        assertEquals(3, running.shell.exitValue())
    }

    /** A script must not inherit an ignored `PIPE`: this loop would then write to the closed pipe until the clock. */
    @Test
    fun aBrokenPipeInsideTheScriptEndsItsWriter() {
        val running = start("while :; do echo up; done | head -n 1")
        assertEquals(emptyList(), running.leftovers())
        assertEquals(0, running.shell.exitValue())
    }

    private companion object {
        const val END_SECONDS = 10L
        const val LOOK_AGAIN_MILLIS = 50L

        /** An earlier wrapper left a watcher behind in 1 to 17 of 100 short runs. */
        const val SHORT_RUNS = 400

        /** 128 and the number of the signal TERM. */
        const val ENDED_BY_TERM = 143
    }
}
