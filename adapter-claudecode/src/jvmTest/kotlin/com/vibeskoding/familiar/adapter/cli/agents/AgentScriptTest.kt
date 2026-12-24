package com.vibeskoding.familiar.adapter.cli.agents

import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.transcript.AgentAction
import com.vibeskoding.familiar.core.transcript.AgentEnd
import com.vibeskoding.familiar.core.transcript.AgentFacts
import com.vibeskoding.familiar.core.transcript.ToolKind
import com.vibeskoding.familiar.host.transcript.AgentsSeen
import org.junit.jupiter.api.Assumptions.assumeTrue
import java.io.BufferedReader
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

private const val WAIT_SECONDS = 20L
private const val START_MILLIS = 1_767_225_600_000L

/** The script on the real shell of this machine, with a home folder of its own. */
class AgentScriptTest {
    private val home: File = Files.createTempDirectory("agents of 'x'").toFile()
    private val folder = File(home, ".claude/projects/-w a/s1/subagents")
    private val ledger = AgentLedger()
    private var shell: Process? = null
    private var output: BufferedReader? = null

    @AfterTest
    fun tearDown() {
        shell?.run {
            descendants().forEach { it.destroyForcibly() }
            destroyForcibly().waitFor(WAIT_SECONDS, TimeUnit.SECONDS)
        }
        home.deleteRecursively()
    }

    private fun start(vararg command: String, path: String = System.getenv("PATH")) {
        val id = checkNotNull(SessionId.parse("s1").getOrNull())
        val script = watchAgentsScript(id, pauseSeconds = 1)
        shell = ProcessBuilder(*command, "-c", script).redirectErrorStream(true).apply {
            environment().clear()
            environment() += mapOf("PATH" to path, "HOME" to home.path)
        }.start().also { output = it.inputReader() }
    }

    private fun nextLine(): String =
        CompletableFuture.supplyAsync { checkNotNull(output).readLine() }.get(WAIT_SECONDS, TimeUnit.SECONDS)

    /** The next list that [isWanted]; a round may fall between two writes of a test. */
    private fun seen(isWanted: (List<AgentFacts>) -> Boolean = { true }): AgentsSeen =
        generateSequence(::nextLine).mapNotNull(ledger::take).first { isWanted(it.agents) }

    private fun transcript(id: String) = File(folder.apply { mkdirs() }, "agent-$id.jsonl")

    private fun about(id: String, json: String) = File(folder.apply { mkdirs() }, "agent-$id.meta.json").writeText(json)

    private fun time(second: Int) = """"timestamp":"2026-01-01T00:00:${second.toString().padStart(2, '0')}.000Z""""

    private fun prompt(text: String) =
        """{"isSidechain":true,"type":"user","message":{"role":"user","content":"$text"},${time(0)}}""" + "\n"

    private fun result(call: String) =
        """{"isSidechain":true,"type":"user","message":{"content":[{"tool_use_id":"$call","type":"tool_result",""" +
            """"content":"ok"}]},${time(2)}}""" + "\n"

    private fun call(id: String, name: String, input: String, second: Int = 1): String {
        val usage = """{"input_tokens":3,"cache_creation_input_tokens":10,"cache_read_input_tokens":100,""" +
            """"output_tokens":7}"""
        val block = """{"type":"tool_use","id":"$id","name":"$name","input":{$input}}"""
        return said("""[$block],"stop_reason":"tool_use","usage":$usage""", second)
    }

    private fun says(text: String, reason: String = "\"end_turn\"") =
        said("""[{"type":"text","text":"$text"}],"stop_reason":$reason""", second = 3)

    private fun said(content: String, second: Int) =
        """{"isSidechain":true,"message":{"model":"claude-opus-5-5-20260101","content":$content},""" +
            """"type":"assistant",${time(second)}}""" + "\n"

    private fun follows() {
        assertEquals(emptyList(), seen().agents)
        about("a1", """{"agentType":"Explore","description":"Find \"it\" é","toolUseId":"toolu_1"}""")
        transcript("a1").writeText(prompt("Look around") + call("c1", "Bash", """"command":"ls \"a\"\tb""""))
        val first = seen { it.isNotEmpty() }.agents.single()
        assertEquals("a1" to "toolu_1", first.id.value to first.callId)
        assertEquals("Explore" to """Find "it" é""", first.type to first.task)
        assertEquals(START_MILLIS to START_MILLIS + 1_000, first.startedAtMillis to first.lastAtMillis)
        assertEquals(AgentAction(ToolKind.Run, """ls "a"${'\t'}b"""), first.last)
        assertEquals(Triple(1L, 120L, "Opus 5.5"), Triple(first.tools, first.tokens, first.model))
        assertEquals(null, first.end)

        // A line that is still being written counts only once, when it is whole.
        val next = result("c1") + call("c2", "Agent", """"description":"Deeper"""", second = 2)
        transcript("a1").appendText(next.dropLast(20))
        seen()
        transcript("a1").appendText(next.takeLast(20))
        val second = seen { it.single().tools == 2L }.agents.single()
        assertEquals(setOf("c2"), second.calls)
        assertEquals(AgentAction(ToolKind.Agent, "Deeper"), second.last)

        transcript("a1").appendText(says("All done"))
        val third = seen { it.single().end != null }.agents.single()
        assertEquals(AgentEnd.Done, third.end)
        assertEquals(AgentAction(null, "All done"), third.last)
        assertEquals(2L to START_MILLIS, third.tools to third.startedAtMillis)
    }

    @Test
    fun anAgentIsSeenWhenItStartsWorksAndEnds() {
        start("/bin/sh")
        follows()
    }

    @Test
    fun theSmallToolsOfARouterReadTheSame() {
        val busyBox = listOf("/bin/busybox", "/usr/bin/busybox").map(::File).firstOrNull { it.canExecute() }
        assumeTrue(busyBox != null)
        val tools = File(home, "tools").apply { mkdirs() }
        for (name in listOf("awk", "cut", "date", "find", "head", "printf", "sleep", "sort", "stat", "tail", "tr")) {
            Files.createSymbolicLink(File(tools, name).toPath(), checkNotNull(busyBox).toPath())
        }
        start(checkNotNull(busyBox).path, "sh", path = tools.path)
        follows()
    }

    @Test
    fun theEndOfAnAgentIsReadFromItsLastLine() {
        transcript("asked").writeText(prompt("p"))
        transcript("called").writeText(prompt("p") + call("c", "Read", """"file_path":"/a""""))
        transcript("unsaid").writeText(prompt("p") + says("Let me look", reason = "null"))
        transcript("done").writeText(prompt("p") + says("Yes"))
        transcript("again").writeText(prompt("p") + says("Yes") + prompt("And this?"))
        transcript("handed").writeText(prompt("p") + call("c", "SubagentHandback", """"message":"m"""") + result("c"))
        transcript("stopped").writeText(prompt("p") + prompt("[Request interrupted by user for tool use]"))
        transcript("failed").writeText(
            prompt("p") + """{"type":"assistant","isApiErrorMessage":true,"message":{"content":[]}}""" + "\n",
        )
        transcript("quoted").writeText(prompt("p") + says("""it says \"type\":\"tool_use\""""))
        start("/bin/sh")
        val expected = mapOf(
            "asked" to null, "called" to null, "unsaid" to null, "done" to AgentEnd.Done, "again" to null,
            "handed" to AgentEnd.Done, "stopped" to AgentEnd.Stopped, "failed" to AgentEnd.Failed,
            "quoted" to AgentEnd.Done,
        )
        val agents = seen().agents
        assertEquals(expected, agents.associate { it.id.value to it.end })
        assertEquals(0L, agents.single { it.id.value == "handed" }.tools)
    }

    @Test
    fun onlyFilesOfThisSessionAreItsAgents() {
        transcript("own").writeText(prompt("p"))
        Files.createSymbolicLink(transcript("linked").toPath(), transcript("own").toPath())
        File(folder, "agent-own.jsonl.bak").writeText(prompt("p"))
        File(folder, "notes.jsonl").writeText(prompt("p"))
        File(home, ".claude/projects/-w a/s2/subagents").mkdirs()
        File(home, ".claude/projects/-w a/s2/subagents/agent-other.jsonl").writeText(prompt("p"))
        start("/bin/sh")
        assertEquals(listOf("own"), seen().agents.map { it.id.value })
    }

    @Test
    fun aReplacedFileStartsAgainAndALoggedRequestIsPassedOver() {
        val logged = """{"type":"api-request-blob","x":{"type":"assistant","y":{"type":"tool_use"}}}""" + "\n"
        transcript("a").writeText(prompt("First") + call("c", "Read", "") + logged + "not json\n\n")
        start("/bin/sh")
        val before = seen().agents.single()
        assertEquals("First" to 1L, before.task to before.tools)
        val other = File(home, "other").apply { writeText(prompt("Another agent with a longer text") + says("x")) }
        other.renameTo(transcript("a"))
        val after = seen { it.single().task != "First" }.agents.single()
        assertEquals("Another agent with a longer text" to 0L, after.task to after.tools)
        assertNotEquals(before, after)
    }

    @Test
    fun aModelIsNamedForPeople() {
        val names = mapOf(
            "claude-opus-5-5" to "Opus 5.5",
            "sonnet-5" to "Sonnet 5",
            "claude-haiku-4-5-20251001[1m]" to "Haiku 4.5",
            "claude-next" to "next",
            "llama:70b" to "llama:70b",
        )
        assertEquals(names.values.toList(), names.keys.map(::readableModel))
    }
}
