package com.vibeskoding.familiar.host.project

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.fake.FakeLink
import com.vibeskoding.familiar.host.transport.ScriptOutput
import kotlinx.coroutines.test.runTest
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration

/** Runs the check in a real shell. */
class FolderCheckTest {
    private val home: File = Files.createTempDirectory("folders").toFile()
    private var runs = 0

    private val shell = object : HostLink by FakeLink() {
        override suspend fun run(script: String, timeout: Duration): Outcome<ScriptOutput, HostError> {
            runs++
            val process = ProcessBuilder("/bin/sh", "-s").start()
            process.outputStream.bufferedWriter().use { it.write(script) }
            val text = process.inputStream.bufferedReader().readText()
            return Outcome.Success(ScriptOutput(process.waitFor(), text, ""))
        }
    }

    @AfterTest
    fun removeHome() {
        File(home, "locked").setReadable(true)
        home.deleteRecursively()
    }

    private fun path(name: String) = File(home, name).path

    @Test
    fun everyPathGetsItsOwnState() = runTest {
        val odd = $$"""it's $(x) `y` "é""""
        listOf(odd, "locked").forEach { File(home, it).mkdirs() }
        File(home, "file").writeText("")
        Files.createSymbolicLink(File(home, "link").toPath(), File(home, odd).toPath())
        Files.createSymbolicLink(File(home, "broken").toPath(), File(home, "nowhere").toPath())
        File(home, "locked").setReadable(false)
        val expected = mapOf(
            path("file") to FolderState.NoFolder,
            path(odd) to FolderState.Usable,
            path("gone") to FolderState.Gone,
            path("link") to FolderState.Usable,
            path("broken") to FolderState.Gone,
            path("locked") to FolderState.Locked,
        )
        val asked = expected.keys.toList() + listOf("relative", "", path("a\u0000b"), path("file"))
        assertEquals(Outcome.Success(expected), shell.checkFolders(asked))
        assertEquals(1, runs)
    }

    @Test
    fun manyPathsAreSplitIntoAFewScripts() = runTest {
        val paths = List(MANY) { path("folder number $it") }
        val states = assertSuccess(shell.checkFolders(paths))
        assertEquals(paths.toSet(), states.keys)
        assertTrue(runs in 2..MANY / 100, "$runs")
    }

    @Test
    fun nothingToAskRunsNothingAndAFailureIsPassedOn() = runTest {
        assertEquals(Outcome.Success(emptyMap()), shell.checkFolders(emptyList()))
        assertEquals(0, runs)
        assertEquals(Outcome.Failure(HostError.Failed("no scripted answer")), FakeLink().checkFolders(listOf("/w")))
    }

    private fun <T> assertSuccess(outcome: Outcome<T, HostError>): T = (outcome as Outcome.Success<T>).value

    private companion object {
        const val MANY = 2_000
    }
}
