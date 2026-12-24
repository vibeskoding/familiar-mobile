package com.vibeskoding.familiar.adapter.cli.sessions

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.FollowUse
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.files.RemoteFiles
import com.vibeskoding.familiar.host.session.WakeError
import com.vibeskoding.familiar.host.terminal.TerminalChannel
import com.vibeskoding.familiar.host.terminal.TerminalSize
import com.vibeskoding.familiar.host.transport.ScriptOutput
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.test.runTest
import java.io.File
import java.nio.file.Files
import java.time.Instant
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration

private const val SESSION = "0a1b2c3d-0000-4000-8000-000000000001"
private const val COPY = "ffeeddcc-0000-4000-8000-000000000002"

/** Writes down every call but the list in `calls`, answers with `answer`, and fails while `fails` exists. */
private val STUB_COMMAND = $$"""
    #!/bin/sh
    if [ "$1" = agents ]; then cat "$HOME/list"; exit; fi
    { printf '%s|' "$@"; pwd; } >> "$HOME/calls"
    if [ "$1" != rm ]; then cat "$HOME/answer"; fi
    [ ! -f "$HOME/fails" ]
""".trimIndent()

/** Runs the real scripts with a stub command in an empty home folder. */
class CliSessionLauncherTest {
    private val home: File = Files.createTempDirectory("launch").toFile()
    private val folder = File(home, "it's a folder").apply { mkdirs() }
    private val calls = File(home, "calls")
    private val row = SessionRow(sessionId = SESSION, cwd = folder.path, title = """-n=x "é"""")

    init {
        list("[]")
        File(home, "answer").writeText("claude attach ${SESSION.take(8)}\n")
        val command = File(home, "bin/claude")
        command.parentFile.mkdirs()
        command.writeText(STUB_COMMAND)
        command.setExecutable(true)
    }

    @AfterTest
    fun removeHome() {
        home.deleteRecursively()
    }

    private fun list(json: String) = File(home, "list").writeText(json)

    private fun job(id: String, json: String) =
        File(home, ".claude/jobs/$id").apply { mkdirs() }.resolve("state.json").writeText(json)

    private fun called(): List<String> = if (calls.exists()) calls.readLines() else emptyList()

    private val link = object : HostLink {
        override val files: RemoteFiles get() = error("not used")

        override suspend fun run(script: String, timeout: Duration): Outcome<ScriptOutput, HostError> {
            val process = ProcessBuilder("/bin/sh", "-s").apply {
                environment().clear()
                environment() += mapOf("HOME" to home.path, "PATH" to "${home.path}/bin:/usr/bin:/bin")
            }.start()
            process.outputStream.bufferedWriter().use { it.write(script) }
            val text = process.inputStream.bufferedReader().readText()
            val problem = process.errorStream.bufferedReader().readText()
            return Outcome.Success(ScriptOutput(process.waitFor(), text, problem))
        }

        override fun follow(script: String, use: FollowUse): Flow<Outcome<String, HostError>> = error("not used")

        override suspend fun openTerminal(command: String, size: TerminalSize): Outcome<TerminalChannel, HostError> =
            error("not used")

        override suspend fun close() = Unit
    }

    private suspend fun resume(row: SessionRow = this.row) = CliSessionLauncher.resume(link, row)

    @Test
    fun aSessionWithoutARecordIsResumedInItsFolderWithItsName() = runTest {
        assertEquals(Outcome.Success(Unit), resume())
        assertEquals(listOf("""--resume|$SESSION|--bg|--name=-n=x "é"|${folder.path}"""), called())
    }

    @Test
    fun aSessionWithARecordGetsNoFlag() = runTest {
        list("""[{"id":"x","sessionId":"$SESSION","kind":"background","state":"done"}]""")
        resume()
        list("[]")
        job(SESSION.take(8), """{ "sessionId": "$SESSION" }""")
        resume()
        job(SESSION.take(8), """{"sessionId":"$COPY","resumeSessionId":"$SESSION"}""")
        resume()
        assertEquals(List(3) { "--resume|$SESSION|--bg|${folder.path}" }, called())
    }

    @Test
    fun theRecordOfAnotherSessionDoesNotCount() = runTest {
        list("""[{"id":"x","sessionId":"$COPY","kind":"background","state":"done"}]""")
        job(SESSION.take(8), """{"sessionId":"$COPY"}""")
        resume()
        assertTrue("--name=" in called().single())
    }

    @Test
    fun aSessionThatRunsIsNotLaunched() = runTest {
        list("""[{"id":"x","sessionId":"$SESSION","kind":"background","pid":7}]""")
        assertEquals(Outcome.Success(Unit), resume())
        list("""[{"sessionId":"$SESSION","kind":"interactive","pid":7}]""")
        assertEquals(Outcome.Failure(WakeError.HeldElsewhere), resume())
        assertEquals(emptyList(), called())
    }

    @Test
    fun whatCannotBeResumedSaysWhy() = runTest {
        assertEquals(Outcome.Failure(WakeError.FolderGone), resume(row.copy(cwd = "${folder.path}/gone")))
        assertEquals(Outcome.Failure(WakeError.FolderGone), resume(row.copy(cwd = null)))
        assertIs<Outcome.Failure<WakeError>>(resume(row.copy(sessionId = "not-a-uuid")))
        assertIs<Outcome.Failure<WakeError>>(resume(row.copy(cwd = "/a\u0000b")))
        assertEquals(emptyList(), called())
        File(home, "answer").writeText("no such option\n")
        File(home, "fails").writeText("")
        assertEquals(Outcome.Failure(WakeError.Host(HostError.Failed("no such option"))), resume())
    }

    private fun copyOf(source: String = SESSION, made: Instant = Instant.now(), more: String = "") {
        File(home, "answer").writeText("claude attach ffeeddcc\n")
        job("ffeeddcc", """{"sessionId":"$COPY","copiedFromSessionId":"$source","createdAt":"$made"$more}""")
    }

    @Test
    fun anEmptyCopyThisLaunchMadeIsRemoved() = runTest {
        copyOf()
        assertEquals(Outcome.Failure(WakeError.Copied(isRemoved = true)), resume())
        assertTrue(called().last().startsWith("rm|ffeeddcc|"))
    }

    private suspend fun assertKept() {
        assertEquals(Outcome.Failure(WakeError.Copied(isRemoved = false)), resume())
        assertTrue(called().none { it.startsWith("rm") }, called().toString())
    }

    @Test
    fun aCopyWithAConversationIsKept() = runTest {
        copyOf()
        File(home, ".claude/projects/-w").apply { mkdirs() }.resolve("$COPY.jsonl").writeText("")
        assertKept()
    }

    @Test
    fun aCopyThatThisLaunchDidNotMakeIsKept() = runTest {
        copyOf(made = Instant.now().minusSeconds(60))
        assertKept()
        copyOf(source = COPY)
        assertKept()
        copyOf()
        list("""[{"id":"ffeeddcc","sessionId":"$COPY","kind":"background"}]""")
        assertKept()
    }

    @Test
    fun aCopyWithAWorktreeOrAnUnknownFormOfOneIsKept() = runTest {
        copyOf(more = ""","worktreePath":"/w/tree"""")
        assertKept()
        copyOf(more = ""","worktreePath":{"path":"/w/tree"}""")
        assertKept()
    }

    @Test
    fun aJobOfAnotherNameThatHoldsTheSameSessionIsNoCopy() = runTest {
        File(home, "answer").writeText("claude attach ffeeddcc\n")
        job("ffeeddcc", """{"sessionId":"$SESSION"}""")
        assertEquals(Outcome.Success(Unit), resume())
    }
}
