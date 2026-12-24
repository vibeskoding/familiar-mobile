package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.session.SessionListError
import com.vibeskoding.familiar.host.transport.HostTransport
import com.vibeskoding.familiar.host.transport.ScriptOutput
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.time.Duration

class CliSessionSourceTest {
    private class Computer(private val answer: Outcome<ScriptOutput, HostError>) : HostTransport {
        val scripts = mutableListOf<String>()

        override suspend fun run(script: String, timeout: Duration): Outcome<ScriptOutput, HostError> {
            scripts += script
            return answer
        }

        override suspend fun close() = Unit
    }

    private suspend fun listOver(exitCode: Int, stdout: String = "", stderr: String = "") =
        CliSessionSource(Computer(Outcome.Success(ScriptOutput(exitCode, stdout, stderr)))).list()

    @Test
    fun everyFieldOfAnEntryReachesTheRow() = runTest {
        val json = """[{"id":"aa000006","sessionId":"s-1","cwd":"/w/\u00fc","name":"fix","startedAt":1796119500000,
            "kind":"background","state":"blocked","status":"idle","waitingFor":"dialog","pid":4246,"new":{"x":1}}]"""
        val expected = SessionRow(
            id = "aa000006",
            sessionId = "s-1",
            cwd = "/w/\u00fc",
            name = "fix",
            startedAt = 1_796_119_500_000,
            kind = "background",
            state = "blocked",
            status = "idle",
            waitingFor = "dialog",
            pid = 4246,
        )
        assertEquals(Outcome.Success(listOf(expected)), listOver(0, json))
    }

    @Test
    fun aFieldOfAnotherTypeCountsAsAbsent() = runTest {
        val json = """[{"id":7,"name":null,"cwd":["/"],"startedAt":"1","pid":1.5,"state":{}}, 3, null]"""
        assertEquals(Outcome.Success(listOf(SessionRow())), listOver(0, json))
    }

    @Test
    fun noSessionsIsAnEmptyList() = runTest {
        assertEquals(emptyList(), listOver(0, "[]\n").getOrNull())
    }

    @Test
    fun outputThatIsNotAListIsAnError() = runTest {
        for (bad in listOf("", "Usage: claude", "{}", "[1,", "Welcome!\n[]", "null")) {
            assertEquals(SessionListError.UnexpectedOutput, listOver(0, bad).errorOrNull(), bad)
        }
    }

    @Test
    fun aMissingCommandIsNamed() = runTest {
        assertEquals(SessionListError.CommandNotFound, listOver(127).errorOrNull())
    }

    @Test
    fun aFailureShowsTheStartOfItsMessageWithoutControlCharacters() = runTest {
        assertEquals(
            SessionListError.CommandFailed(1, "[31mnot signed in run login"),
            listOver(1, "[]", "\u001b[31mnot signed in\n\u202erun login\n").errorOrNull(),
        )
        assertEquals(SessionListError.CommandFailed(2, "from stdout"), listOver(2, "from stdout").errorOrNull())
        assertEquals(SessionListError.CommandFailed(1, "x".repeat(200)), listOver(1, "", "x".repeat(201)).errorOrNull())
    }

    @Test
    fun aBrokenConnectionIsPassedOn() = runTest {
        val source = CliSessionSource(Computer(Outcome.Failure(HostError.TimedOut)))
        assertEquals(SessionListError.Transport(HostError.TimedOut), source.list().errorOrNull())
    }

    @Test
    fun theScriptOnlyRunsTheListCommandAndNamesNoFileOfTheAgent() = runTest {
        val computer = Computer(Outcome.Success(ScriptOutput(0, "[]", "")))
        assertEquals(emptyList(), CliSessionSource.factory.over(computer).list().getOrNull())
        val script = computer.scripts.single()
        assertEquals("exec \"\$cli\" agents --json --all", script.trim().lines().last())
        assertFalse(">>" in script, script)
        assertFalse(".claude" in script, script)
        assertFalse(Regex("""(^|\s)>\s*[^&/]""").containsMatchIn(script.replace("2>/dev/null", "")), script)
    }
}
