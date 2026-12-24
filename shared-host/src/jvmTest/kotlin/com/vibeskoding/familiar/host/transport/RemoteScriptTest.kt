package com.vibeskoding.familiar.host.transport

import com.vibeskoding.familiar.core.result.getOrNull
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds

/** Runs the wrapper in a real shell, as sshd does, and proves that it leaves no process behind however it ends. */
class RemoteScriptTest {
    private val endless = "echo up; while :; do sleep 1; done"

    /** A running script and every process it started, seen once all its groups are up. */
    private class Running(val shell: Process) {
        val firstLine: String? = shell.inputStream.bufferedReader().readLine()
        private val started: List<ProcessHandle> = run {
            val latest = System.nanoTime() + TimeUnit.SECONDS.toNanos(END_SECONDS)
            while (shell.children().count() < GROUPS && System.nanoTime() < latest) Thread.onSpinWait()
            shell.descendants().toList()
        }

        init {
            assertTrue(started.size >= GROUPS, "only ${started.size} processes started")
        }

        /** Waits for the end of all of them; the ones still alive after [END_SECONDS] are ended here and returned. */
        fun leftovers(): List<Long> {
            val ends = (started.map { it.onExit() } + shell.onExit()).toTypedArray<CompletableFuture<*>>()
            CompletableFuture.allOf(*ends).completeOnTimeout(null, END_SECONDS, TimeUnit.SECONDS).join()
            return started.filter { it.isAlive }.onEach { it.destroyForcibly() }.map { it.pid() }
        }
    }

    private fun start(script: String, timeout: Duration = 1.days): Running {
        val shell = ProcessBuilder("/bin/sh", "-s").start()
        val wrapped = assertNotNull(remoteScript(script, runId = 7, timeout = timeout).getOrNull())
        shell.outputStream.write(wrapped.encodeToByteArray())
        shell.outputStream.flush()
        return Running(shell).also { assertEquals("up", it.firstLine) }
    }

    @Test
    fun aDroppedConnectionLeavesNoWatcherBehind() {
        val running = start(endless)
        running.shell.inputStream.close()
        running.shell.errorStream.close()
        running.shell.outputStream.close()
        assertEquals(emptyList(), running.leftovers())
    }

    @Test
    fun aKilledShellLeavesNoWatcherBehind() {
        val running = start(endless)
        running.shell.destroyForcibly()
        running.shell.outputStream.close()
        assertEquals(emptyList(), running.leftovers())
    }

    @Test
    fun aClosedInputEndsTheScript() {
        val running = start(endless)
        running.shell.outputStream.close()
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

    private companion object {
        const val END_SECONDS = 10L

        /** The script, the clock and the watcher of the input. */
        const val GROUPS = 3

        /** 128 and the number of the signal TERM. */
        const val ENDED_BY_TERM = 143
    }
}
