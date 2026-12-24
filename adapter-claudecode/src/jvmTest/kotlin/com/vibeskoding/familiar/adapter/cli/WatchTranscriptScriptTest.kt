package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.getOrNull
import java.io.BufferedReader
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.appendText
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteRecursively
import kotlin.io.path.moveTo
import kotlin.io.path.pathString
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

private const val WAIT_SECONDS = 20L

/** The script on the real shell of this machine, with a home folder of its own. */
class WatchTranscriptScriptTest {
    private val home: Path = Files.createTempDirectory("watch of the 'transcript'")
    private val id = checkNotNull(SessionId.parse("s-1_x").getOrNull())
    private val shell = ProcessBuilder("/bin/sh", "-c", watchFileScript(MainTranscript.pathOf(id)))
        .apply {
            val path = environment()["PATH"]
            environment().clear()
            environment() += mapOf("PATH" to path, "HOME" to home.pathString)
        }
        .redirectErrorStream(true)
        .start()
    private val output: BufferedReader = shell.inputReader()

    private fun nextLine(): String =
        CompletableFuture.supplyAsync { output.readLine() }.get(WAIT_SECONDS, TimeUnit.SECONDS)

    private fun nextSighting(): TranscriptSighting = generateSequence(::nextLine).firstNotNullOf(::transcriptSighting)

    private fun folder(name: String): Path = home.resolve(".claude/projects").resolve(name).createDirectories()

    @OptIn(ExperimentalPathApi::class)
    @AfterTest
    fun tearDown() {
        shell.destroy()
        shell.waitFor(WAIT_SECONDS, TimeUnit.SECONDS)
        home.deleteRecursively()
    }

    @Test
    fun aTranscriptIsSeenWhenItAppearsGrowsAndMoves() {
        assertEquals("", nextLine())
        folder("a b").resolve("s-1_xy.jsonl").writeText("another conversation")
        val written = home.resolve("written").also { it.writeText("12345") }
        val file = written.moveTo(folder("a b").resolve("s-1_x.jsonl"))
        val first = nextSighting()
        assertEquals(TranscriptSighting(file.pathString, first.file, 5L), first)

        file.appendText("\u00e9\n")
        assertEquals(first.copy(size = 8L), nextSighting())

        val moved = file.moveTo(folder("c").resolve("s-1_x.jsonl"))
        assertEquals(first.copy(path = moved.pathString, size = 8L), nextSighting())
    }
}
