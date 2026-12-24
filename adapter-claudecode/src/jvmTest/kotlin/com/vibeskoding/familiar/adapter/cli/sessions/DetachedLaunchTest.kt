package com.vibeskoding.familiar.adapter.cli.sessions

import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.transport.remoteScript
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val WAIT_SECONDS = 20L
private const val LOOK_AGAIN_MILLIS = 20L

/** The shell of macOS, which has no `setsid`. */
private const val BASH = "/bin/bash"

/** Everything the scripts and the command use, apart from the tools that make a session. */
private val TOOLS = listOf("sh", "cat", "sleep", "mktemp", "rm", "head", "tr")

/**
 * The command at its worst: the session it starts stays in the same process group and holds every descriptor it got.
 * The real one is expected to do better, and must not be relied on for it.
 */
private val CARELESS_COMMAND = $$"""
    #!/bin/sh
    if [ -f "$HOME/slow" ]; then echo x > "$HOME/started"; while [ -f "$HOME/slow" ]; do sleep 0.05; done; fi
    if [ -f "$HOME/hangs" ]; then trap "" TERM; while :; do sleep 0.05; done; fi
    sleep 7777 &
    echo "$!" > "$HOME/session"
    printf 'line\tone\nclaude attach 0a1b2c3d\n'
    exit 3
""".trimIndent()

/** Starts a careless command through the wrapper of every remote script, and looks at what stays. Needs `/proc`. */
class DetachedLaunchTest {
    private val home: File = Files.createTempDirectory("detached").toFile()
    private val tools = File(home, "tools").apply { mkdirs() }
    private val command = File(home, "command").apply {
        writeText(CARELESS_COMMAND)
        setExecutable(true)
    }

    init {
        TOOLS.forEach(::offer)
    }

    @AfterTest
    fun endWhatIsLeft() {
        File(home, "slow").delete()
        ours().forEach { it.destroyForcibly() }
        home.deleteRecursively()
    }

    private fun offer(tool: String) {
        val real = listOf("/usr/bin", "/bin").map { Path.of(it, tool) }.first(Files::exists)
        Files.createSymbolicLink(tools.toPath().resolve(tool), real)
    }

    private fun flag(name: String) = File(home, name).writeText("")

    private fun start(shell: String = "/bin/sh", limit: Duration = 1.minutes): Process {
        val script = listOf(detachedLaunch(limit), "launch '${command.path}' a 'b c'", "echo end", "")
            .joinToString(System.lineSeparator())
        val process = ProcessBuilder(shell, "-s").apply {
            environment().clear()
            environment() += mapOf("HOME" to home.path, "PATH" to tools.path, "TMPDIR" to home.path)
        }.start()
        val wrapped = assertNotNull(remoteScript(script, runId = 7, timeout = 2.minutes).getOrNull())
            .replace("/bin/sh", shell)
        process.outputStream.write(wrapped.encodeToByteArray())
        process.outputStream.flush()
        return process
    }

    /** Every process with this home folder in its environment, whatever group or session it is in. */
    private fun ours(): List<ProcessHandle> = ProcessHandle.allProcesses()
        .filter { it.isAlive && "HOME=${home.path}" in environmentOf(it) }.toList()

    /** Empty for a process of another user and for one that has just ended. */
    private fun environmentOf(process: ProcessHandle): List<String> = try {
        Files.readAllBytes(Path.of("/proc/${process.pid()}/environ")).decodeToString().split('\u0000')
    } catch (_: IOException) {
        emptyList()
    }

    /** Looks until [isDone] holds or the time is up; the assertion that follows decides. */
    private fun await(isDone: () -> Boolean) {
        val latest = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_SECONDS)
        while (!isDone() && System.nanoTime() < latest) TimeUnit.MILLISECONDS.sleep(LOOK_AGAIN_MILLIS)
    }

    private fun session(): Long {
        val file = File(home, "session")
        await { file.exists() && file.readText().endsWith('\n') }
        return file.readText().trim().toLong()
    }

    /** The fields after the name: 2 is the process group, 3 the session. */
    private fun groupAndSession(pid: Long): List<Long> {
        val fields = Files.readString(Path.of("/proc/$pid/stat")).substringAfterLast(") ").split(' ')
        return fields.subList(2, 4).map(String::toLong)
    }

    private fun assertOnlyTheSessionStays(script: Process): Long {
        val session = session()
        await { ours().map { it.pid() } == listOf(session) }
        assertEquals(listOf(session), ours().map { it.pid() }, ours().map { it.info().commandLine() }.toString())
        assertFalse(script.isAlive)
        val descriptors = Files.list(Path.of("/proc/$session/fd")).use { files ->
            files.map { Files.readSymbolicLink(it).toString() }.toList()
        }
        assertTrue(descriptors.none { it.startsWith("pipe:") || it.startsWith("socket:") }, descriptors.toString())
        assertFalse(environmentOf(ProcessHandle.of(session).get()).any { it.startsWith("FAMILIAR_") })
        assertEquals(emptyList(), home.list().orEmpty().filter { it.startsWith("familiar.") })
        return session
    }

    private fun assertLaunches(shell: String = "/bin/sh", isOwnSession: Boolean = true) {
        val script = start(shell)
        val lines = script.inputStream.bufferedReader().readLines().map { it.split('\t') }
        assertEquals(listOf(listOf("X", "3", "line one claude attach 0a1b2c3d "), listOf("end")), lines)
        val (group, own) = groupAndSession(assertOnlyTheSessionStays(script))
        assertNotEquals(script.pid(), group)
        if (isOwnSession) assertEquals(group, own)
    }

    @Test
    fun onLinuxTheSessionOutlivesTheScript() {
        offer("setsid")
        assertLaunches()
    }

    @Test
    fun withoutSetsidPerlDoesTheSame() {
        offer("perl")
        assertLaunches(shell = BASH)
    }

    /** Only Bash, the shell of macOS, has job control without a terminal. */
    @Test
    fun withNeitherOfThemAGroupOfItsOwnIsEnough() {
        assertLaunches(shell = BASH, isOwnSession = false)
    }

    @Test
    fun aLaunchGoesOnWhenThePhoneLeavesInTheMiddle() {
        offer("setsid")
        flag("slow")
        val script = start()
        await { File(home, "started").exists() }
        script.inputStream.close()
        script.outputStream.close()
        assertTrue(script.waitFor(WAIT_SECONDS, TimeUnit.SECONDS))
        File(home, "slow").delete()
        assertOnlyTheSessionStays(script)
    }

    @Test
    fun aCommandThatHangsIsEndedAndLeavesNothing() {
        offer("setsid")
        flag("hangs")
        val script = start(limit = 1.seconds)
        assertTrue(script.inputStream.bufferedReader().readText().startsWith("X\t137\t"))
        await { ours().isEmpty() }
        assertEquals(emptyList(), ours().map { it.info().commandLine() })
    }

    @Test
    fun aComputerWithoutSpaceForAFileSaysSo() {
        offer("setsid")
        File(tools, "mktemp").delete()
        Files.createSymbolicLink(tools.toPath().resolve("mktemp"), Path.of("/usr/bin/false"))
        assertTrue(start().inputStream.bufferedReader().readText().startsWith("X\t1\tno temporary file"))
    }
}
