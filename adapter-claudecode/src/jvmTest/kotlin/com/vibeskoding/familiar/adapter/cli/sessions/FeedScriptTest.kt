package com.vibeskoding.familiar.adapter.cli.sessions

import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.host.session.SessionReading
import com.vibeskoding.familiar.host.transport.remoteScript
import org.junit.jupiter.api.Assumptions.assumeTrue
import java.io.File
import java.nio.file.Files
import java.time.Instant
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** Runs the real script with a stub command in an empty home folder, as the computer would. */
class FeedScriptTest {
    private val home: File = Files.createTempDirectory("feed").toFile()
    private val project = File(home, ".claude/projects/-w-app").apply { mkdirs() }
    private val command = File(home, "bin/claude").apply { parentFile.mkdirs() }

    @AfterTest
    fun removeHome() {
        home.deleteRecursively()
    }

    private fun answer(json: String, exitCode: Int = 0) {
        command.writeText(listOf("#!/bin/sh", "cat <<'END'", json, "END", "exit $exitCode", "").joinToString("\n"))
        command.setExecutable(true)
    }

    private fun conversation(id: String, vararg lines: String, seconds: Long = 1_000) {
        val file = File(project, "$id.jsonl")
        file.writeText(lines.joinToString("\n", postfix = "\n"))
        file.setLastModified(seconds * 1_000)
    }

    private fun user(text: String, extra: String = "") =
        """{"type":"user","message":{"role":"user","content":"$text"},"cwd":"/w/app"$extra}"""

    private fun assistant(content: String, extra: String = "") =
        """{"type":"assistant"$extra,"message":{"type":"message","content":[$content]}}"""

    private val text = """{"type":"text","text":"ok"}"""

    /** Starts the script with the tools of [toolPath] only. */
    private fun start(script: String, toolPath: String, vararg shell: String): Process =
        ProcessBuilder(*shell, "-s").redirectErrorStream(true).apply {
            environment().clear()
            environment() += mapOf("HOME" to home.path, "PATH" to toolPath, "SHELL" to "/bin/sh")
        }.start().also { process -> process.outputStream.bufferedWriter().use { it.write(script) } }

    private fun Process.end() {
        descendants().forEach { it.destroyForcibly() }
        destroyForcibly().waitFor(END_SECONDS, TimeUnit.SECONDS)
    }

    /** Reads until [rounds] rounds ended, calling [between] after each, then ends the script. */
    private fun readings(
        since: Long = 0,
        rounds: Int = 1,
        known: List<SessionRow> = emptyList(),
        process: Process = start(feedScript(since, pauseSeconds = 1), "${command.parent}:/usr/bin:/bin", "/bin/sh"),
        between: (Int) -> Unit = {},
    ): List<SessionReading> {
        val ledger = SessionLedger(known)
        val found = mutableListOf<SessionReading>()
        try {
            val lines = process.inputStream.bufferedReader().lineSequence().iterator()
            while (found.count { it.isComplete } < rounds && lines.hasNext()) {
                val reading = ledger.take(lines.next())?.getOrNull() ?: continue
                found += reading
                if (reading.isComplete) between(found.count { it.isComplete })
            }
        } finally {
            process.end()
        }
        return found
    }

    private fun rows(): Map<String?, SessionRow> = readings().last().rows.associateBy { it.sessionId }

    @Test
    fun jobsAndSavedConversationsArriveTogether() {
        answer(
            """[{"id":"j1","sessionId":"job","kind":"background","state":"working",
            "cwd":"/w/app"}]""",
        )
        conversation("job", user("Do it"), assistant(text), seconds = 3_000)
        conversation("saved", user("First prompt"), assistant(text), """{"type":"ai-title","aiTitle":"Given"}""")
        val rows = rows()
        assertEquals("Do it", rows["job"]?.title)
        assertEquals(3_000_000, rows["job"]?.lastActivity)
        assertEquals("Given" to "/w/app", rows["saved"]?.title to rows["saved"]?.cwd)
        assertEquals("done", rows["saved"]?.endState)
    }

    @Test
    fun theEndStateIsReadFromTheLastTurn() {
        answer("[]")
        val tool = { name: String -> """{"type":"tool_use","id":"t","name":"$name","input":{}}""" }
        conversation("asked", user("p"), assistant(tool("AskUserQuestion")))
        conversation("tool", user("p"), assistant(tool("Bash")))
        conversation("api", user("p"), assistant(text, ""","isApiErrorMessage":true"""))
        conversation("stopped", user("p"), user("[Request interrupted by user]"))
        conversation("unanswered", user("p"))
        conversation("command", user("p"), assistant(text), user("<command-name>/clear</command-name>"))
        conversation("side", user("p"), assistant(text), user("x", ""","isSidechain":true"""))
        conversation("quoted", user("p"), assistant("""{"type":"text","text":"say \"type\":\"user\" now"}"""))
        conversation("cut", user("p"), assistant(text), """{"type":"user","message":{"content":"half""")
        conversation("empty")
        val expected = mapOf(
            "asked" to "waiting", "tool" to "failed", "api" to "failed", "stopped" to "interrupted",
            "unanswered" to "failed", "command" to "done", "side" to "done", "quoted" to "done", "cut" to "done",
            "empty" to null,
        )
        assertEquals(expected, rows().mapValues { it.value.endState }.mapKeys { it.key.orEmpty() })
    }

    @Test
    fun titlesUnicodeAndForksSurviveTheTrip() {
        answer("[]")
        val mark = ""","forkedFrom":{"sessionId":"origin","messageUuid":"m"}"""
        conversation("origin", user("Start"), assistant(text), seconds = 1_000)
        conversation(
            "fork",
            user("Start", mark),
            """{"type":"custom-title","customTitle":"tab\tand \"é\" 😀"}""",
            seconds = 2_000,
        )
        conversation(
            "long",
            user("word ".repeat(1_000)),
            """{"type":"attachment","x":"${"y".repeat(400_000)}"}""",
            assistant(text),
        )
        val rows = rows()
        assertEquals("tab\tand " + '"' + "é" + '"' + " 😀", rows["fork"]?.title)
        assertEquals("origin", rows["fork"]?.forkedFrom)
        assertEquals("fork", rows["origin"]?.rewoundTo)
        assertEquals("done", rows["long"]?.endState)
        assertTrue(assertNotNull(rows["long"]?.title).length < 1_000)
    }

    @Test
    fun onlyAChangeWakesThePhoneAndADeletedFileLeaves() {
        answer("[]")
        conversation("a", user("A"))
        conversation("b", user("B"))
        val readings = readings(rounds = 2) { round ->
            if (round == 1) {
                File(project, "a.jsonl").delete()
                conversation("b", user("B"), assistant(text), seconds = 5_000)
            }
        }
        // One reading for the first list, one for each of the two rounds; a round without a change gives none.
        assertEquals(listOf(false, true, true), readings.map { it.isComplete })
        assertEquals(listOf("b" to "done"), readings.last().rows.map { it.sessionId to it.endState })
    }

    @Test
    fun aKnownListIsOnlyCompleted() {
        answer("[]")
        conversation("old", user("From the file"), seconds = 1_000)
        conversation("new", user("New"), seconds = 9_000)
        val known = listOf(SessionRow(sessionId = "old", title = "From the phone", lastActivity = 1_000_000))
        val rows = readings(since = 5_000, known = known).last().rows
        assertEquals(setOf("From the phone", "New"), rows.map { it.title }.toSet())
    }

    @Test
    fun aComputerWithoutTheCommandStillAnswers() {
        val process = start(feedScript(0), "/usr/bin:/bin", "/bin/sh")
        try {
            val lines = process.inputStream.bufferedReader().lineSequence().takeWhile { it != "E" }.toList()
            assertTrue("A\t127\t" in lines, lines.toString())
            assertFalse(lines.any { it.startsWith("S") })
        } finally {
            process.end()
        }
    }

    @Test
    fun theToolsOfBusyBoxGiveTheSameList() {
        val busyBox = listOf("/bin/busybox", "/usr/bin/busybox").map(::File).firstOrNull { it.canExecute() }
        assumeTrue(busyBox != null, "BusyBox is not installed")
        val names = ProcessBuilder("$busyBox", "--list").start().inputStream.bufferedReader().readLines()
        val tools = File(home, "tools").apply { mkdirs() }
        names.forEach { Files.createSymbolicLink(File(tools, it).toPath(), checkNotNull(busyBox).toPath()) }
        answer("[]")
        conversation("a", user("Größe 😀"), assistant(text), seconds = 2_000)
        conversation("b", user("B"), user("[Request interrupted by user]"))
        val path = "${command.parent}:$tools"
        val process = start(feedScript(0, pauseSeconds = 1), path, "$busyBox", "sh")
        val rows = readings(process = process).last().rows
        val expected = setOf(Triple("a", "Größe 😀", "done"), Triple("b", "B", "interrupted"))
        assertEquals(expected, rows.map { Triple(it.sessionId.orEmpty(), it.title, it.endState) }.toSet())
    }

    @Test
    fun aListCommandThatHangsEndsWhenThePhoneGoes() {
        val pidFile = File(home, "pid")
        command.writeText(
            "#!/bin/sh\necho $$ > '${pidFile.path}.new'; mv '${pidFile.path}.new' '${pidFile.path}'; exec sleep 300\n",
        )
        command.setExecutable(true)
        val wrapped = checkNotNull(remoteScript(feedScript(0), runId = 1, timeout = 1.minutes).getOrNull())
        val process = ProcessBuilder("/bin/sh", "-s").apply {
            environment().clear()
            environment() += mapOf("HOME" to home.path, "PATH" to "${command.parent}:/usr/bin:/bin")
        }.start()
        try {
            val input = process.outputStream
            input.write(wrapped.toByteArray())
            input.flush()
            assertTrue(waitFor { pidFile.exists() }, "the list command never started")
            val listing = ProcessHandle.of(pidFile.readText().trim().toLong())
            input.close()
            assertTrue(waitFor { listing.isEmpty || !listing.get().isAlive }, "the list command outlived the phone")
        } finally {
            process.end()
        }
    }

    /** The person closes the tab on the computer; the phone must not wait for the next round to know (US-049.3). */
    @Test
    fun aSessionThatAnEditorLetGoIsFreeAtOnce() {
        conversation("held", user("in the editor"))
        val window = ProcessBuilder("/bin/sh", "-c", "sleep 300 & echo $!; wait", "sh", "--type=extensionHost").start()
        val session = window.inputStream.bufferedReader().readLine().toLong()
        answer("""[{"sessionId":"held","kind":"interactive","pid":$session}]""")
        val began = System.nanoTime()
        try {
            val script = feedScript(sinceSeconds = 0, pauseSeconds = LONG_PAUSE_SECONDS)
            val process = start(script, "${command.parent}:/usr/bin:/bin", "/bin/sh")
            val readings = readings(rounds = 2, process = process) { round ->
                if (round == 1) {
                    answer("[]")
                    ProcessHandle.of(session).ifPresent { it.destroyForcibly() }
                }
            }.filter { it.isComplete }
            assertEquals(listOf(true, false), readings.map { it.rows.single().inOtherWindow })
        } finally {
            ProcessHandle.of(session).ifPresent { it.destroyForcibly() }
            window.destroyForcibly()
        }
        val seconds = TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - began)
        assertTrue(seconds < LONG_PAUSE_SECONDS / 2, "it took $seconds s")
    }

    /**
     * A process table in place of the computer's: the feed runs under the connection 101, one attach client comes from
     * it and one, [holder], from a terminal at the computer.
     */
    private fun table(feed: Long, holder: Long?) {
        File(home, "table").writeText(
            listOfNotNull(
                "  PID  PPID COMMAND",
                "    1     0 /sbin/init",
                "  100     1 sshd: u [priv]",
                "  101   100 sshd: u@notty",
                "$feed 101 /bin/sh -s",
                "  200   101 claude attach aaaaaaaa",
                "  300     1 tmux",
                holder?.let { "$it 300 /home/u/.local/bin/claude attach bbbbbbbb" },
            ).joinToString("\n", postfix = "\n"),
        )
    }

    /** US-050: a client at the computer makes a background session held, the phone's own connection does not. */
    @Test
    fun aSessionAttachedAtTheComputerIsMarkedUntilTheClientEnds() {
        val jobs = listOf("aaaaaaaa" to "mine", "bbbbbbbb" to "held").joinToString(",", "[", "]") { (id, session) ->
            """{"id":"$id","sessionId":"$session","kind":"background","pid":1,"state":"working"}"""
        }
        answer(jobs)
        val listing = """
            |#!/bin/sh
            |cat "${'$'}HOME/table"
            |
        """.trimMargin()
        File(command.parent, "ps").apply { writeText(listing) }.setExecutable(true)
        val client = ProcessBuilder("sleep", "300").start()
        val process = ProcessBuilder("/bin/sh", "-s").redirectErrorStream(true).apply {
            environment().clear()
            environment() += mapOf("HOME" to home.path, "PATH" to "${command.parent}:/usr/bin:/bin")
        }.start()
        table(process.pid(), client.pid())
        process.outputStream.bufferedWriter().use { it.write(feedScript(0, pauseSeconds = LONG_PAUSE_SECONDS)) }
        val began = System.nanoTime()
        try {
            val readings = readings(rounds = 2, process = process) { round ->
                if (round == 1) {
                    table(process.pid(), holder = null)
                    client.destroyForcibly()
                }
            }.filter { it.isComplete }
            val held = readings.map { reading -> reading.rows.associate { it.sessionId to it.attachedElsewhere } }
            assertEquals(listOf(false to true, false to false), held.map { it["mine"] to it["held"] })
        } finally {
            client.destroyForcibly()
        }
        val seconds = TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - began)
        assertTrue(seconds < LONG_PAUSE_SECONDS / 2, "it took $seconds s")
    }

    /** Polls because the process belongs to the script, not to this test; it gives up after [END_SECONDS]. */
    private fun waitFor(condition: () -> Boolean): Boolean {
        val end = System.nanoTime() + TimeUnit.SECONDS.toNanos(END_SECONDS)
        while (!condition() && System.nanoTime() < end) Thread.sleep(POLL_MILLIS)
        return condition()
    }

    private fun agentFile(session: String, agent: String): File =
        File(project, "$session/subagents/agent-$agent.jsonl").apply { parentFile.mkdirs() }

    private fun agentLine(content: String, stop: String): String {
        val message = """"message":{"content":[$content],"stop_reason":"$stop"}"""
        return """{"type":"assistant","timestamp":"${Instant.now()}",$message}""" + "\n"
    }

    @Test
    fun countsTheRunningAgentsOfAListedSessionAndNoticesThatOneEnded() {
        val id = "0f7a2c1e-1111-4222-8333-444455556666"
        answer("""[{"sessionId":"$id","pid":1,"cwd":"/w/app","kind":"background","state":"working"}]""")
        val call = """{"type":"tool_use","id":"t1","name":"Bash","input":{"command":"ls"}}"""
        agentFile(id, "a1").writeText(agentLine(call, "tool_use"))
        agentFile(id, "a2").writeText(agentLine(call, "tool_use"))
        agentFile(id, "old").apply { writeText(agentLine(call, "tool_use")) }
            .setLastModified(System.currentTimeMillis() - 20.minutes.inWholeMilliseconds)

        val counts = readings(rounds = 2) { round ->
            if (round == 1) agentFile(id, "a1").appendText(agentLine(text, "end_turn"))
        }.filter { it.isComplete }.map { reading -> reading.rows.single { it.sessionId == id }.runningAgents }

        assertEquals(listOf(2, 1), counts)
    }

    private companion object {
        const val END_SECONDS = 5L
        const val LONG_PAUSE_SECONDS = 30
        const val POLL_MILLIS = 20L
    }
}
