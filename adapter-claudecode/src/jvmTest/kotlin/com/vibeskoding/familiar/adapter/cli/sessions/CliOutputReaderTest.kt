package com.vibeskoding.familiar.adapter.cli.sessions

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.host.session.ChangeError
import kotlinx.coroutines.test.runTest
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Prints 250 numbered lines for one job and refuses every other. */
private val STUB_COMMAND = $$"""
    #!/bin/sh
    if [ "$2" = eeeeeeee ]; then printf 'no\r\n  \033such\007 job\n' >&2; exit 3; fi
    if [ "$2" != 0a1b2c3d ]; then echo "no such job" >&2; exit 3; fi
    i=1; while [ $i -le 250 ]; do echo "line $i"; i=$((i + 1)); done
""".trimIndent()

class CliOutputReaderTest {
    private val home: File = Files.createTempDirectory("output").toFile()

    init {
        File(home, "bin").mkdirs()
        File(home, "bin/claude").apply { writeText(STUB_COMMAND) }.setExecutable(true)
    }

    @AfterTest
    fun removeHome() {
        home.deleteRecursively()
    }

    private suspend fun recent(id: String?) = CliOutputReader.recent(HomeLink(home), SessionRow(id = id))

    @Test
    fun onlyTheLastTwoHundredLinesCome() = runTest {
        val lines = (recent("0a1b2c3d") as Outcome.Success).value.trimEnd().lines()

        assertEquals(RECENT_LINES to ("line 51" to "line 250"), lines.size to (lines.first() to lines.last()))
    }

    @Test
    fun aRefusalComesInTheCommandsOwnWords() = runTest {
        assertEquals(Outcome.Failure(ChangeError.Refused("no such job")), recent("ffffffff"))
    }

    @Test
    fun aRefusalIsCleanedBeforeItIsShown() = runTest {
        assertEquals(Outcome.Failure(ChangeError.Refused("no such job")), recent("eeeeeeee"))
    }

    @Test
    fun nothingButAJobIdReachesTheScript() = runTest {
        listOf(null, "", "0a1b2c3d; echo x", "\$(echo)").forEach {
            assertEquals(Outcome.Failure(ChangeError.NotRunning), recent(it), it)
        }
    }
}
