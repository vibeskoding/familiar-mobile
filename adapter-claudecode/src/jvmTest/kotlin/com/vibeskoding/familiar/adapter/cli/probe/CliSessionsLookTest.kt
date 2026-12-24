package com.vibeskoding.familiar.adapter.cli.probe

import com.vibeskoding.familiar.adapter.cli.sessions.HomeLink
import com.vibeskoding.familiar.core.computer.SessionsFinding
import com.vibeskoding.familiar.core.session.BackgroundOff
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class CliSessionsLookTest {
    private val home: File = createTempDirectory("sessions").toFile()

    @AfterTest
    fun remove() {
        home.deleteRecursively()
    }

    private suspend fun lookWith(body: String): SessionsFinding {
        File(home, "bin").mkdirs()
        File(home, "bin/claude").apply {
            writeText("#!/bin/sh\n$body\n")
            setExecutable(true)
        }
        return CliSessionsLook().look(HomeLink(home))
    }

    @Test
    fun aListThatCanBeReadWorks() = runTest {
        assertEquals(SessionsFinding.Works, lookWith("echo '[]'"))
    }

    @Test
    fun aCommandThatFailsSaysWhatItWrote() = runTest {
        assertEquals(SessionsFinding.Fails("not signed in"), lookWith("printf 'not signed in' >&2; exit 1"))
    }

    @Test
    fun aRefusalOfBackgroundSessionsSaysWhy() = runTest {
        val refusal = """echo "error: unknown option '--json'" >&2; exit 1"""
        assertEquals(SessionsFinding.Off(BackgroundOff.TooOld), lookWith(refusal))
    }

    @Test
    fun otherOutputIsNoList() = runTest {
        assertEquals(SessionsFinding.Unreadable, lookWith("echo hello"))
    }
}
