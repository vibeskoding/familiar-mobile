package com.vibeskoding.familiar.adapter.cli.sessions

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.BackgroundOff
import com.vibeskoding.familiar.host.session.SessionListError
import kotlinx.coroutines.test.runTest
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Runs the real script with a stub command that lists nothing or refuses. */
class CliBackgroundCheckTest {
    private val home: File = Files.createTempDirectory("check").toFile()

    @AfterTest
    fun removeHome() {
        home.deleteRecursively()
    }

    private fun command(script: String) = File(home, "bin/claude").apply {
        parentFile.mkdirs()
        writeText("#!/bin/sh\n$script\n")
        setExecutable(true)
    }

    private suspend fun check() = CliBackgroundCheck.check(HomeLink(home))

    @Test
    fun aCommandThatListsHasThem() = runTest {
        command("echo '[]'")
        assertEquals<Outcome<BackgroundOff?, SessionListError>>(Outcome.Success(null), check())
    }

    @Test
    fun aRefusalGivesTheReason() = runTest {
        command("""echo "'claude agents --json' is disabled by the 'disableAgentView' setting." >&2; exit 1""")
        assertEquals<Outcome<BackgroundOff?, SessionListError>>(Outcome.Success(BackgroundOff.Setting), check())
    }

    @Test
    fun anotherFailureStaysOne() = runTest {
        command("echo 'out of memory' >&2; exit 3")
        val failed = SessionListError.CommandFailed(3, "out of memory")
        assertEquals<Outcome<BackgroundOff?, SessionListError>>(Outcome.Failure(failed), check())
        command("echo 'no list'")
        val unexpected = SessionListError.UnexpectedOutput
        assertEquals<Outcome<BackgroundOff?, SessionListError>>(Outcome.Failure(unexpected), check())
    }
}
