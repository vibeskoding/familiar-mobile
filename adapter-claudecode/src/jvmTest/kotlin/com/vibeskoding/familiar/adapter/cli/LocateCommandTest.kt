package com.vibeskoding.familiar.adapter.cli

import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Runs the search for the command with a plain shell in an empty home folder. */
class LocateCommandTest {
    private val home: File = Files.createTempDirectory("locate").toFile()
    private val onPath = command("bin/claude")

    @AfterTest
    fun removeHome() {
        home.deleteRecursively()
    }

    private fun command(name: String): File = File(home, name).apply {
        parentFile.mkdirs()
        writeText("#!/bin/sh\n")
        setExecutable(true)
    }

    /** The command that was found, and the first folder of the search path. */
    private fun found(chosen: String?): Pair<String, String> {
        val script = LOCATE_COMMAND + "\n" + $$"""printf '%s\n%s\n' "$cli" "${PATH%%:*}"""" + "\n"
        val process = ProcessBuilder("/bin/sh", "-c", script).apply {
            environment().clear()
            environment() += mapOf("HOME" to home.path, "PATH" to "${home.path}/bin:/usr/bin:/bin")
            chosen?.let { environment()["FAMILIAR_CLI"] = it }
        }.start()
        val (cli, folder) = process.inputStream.bufferedReader().readLines()
        return cli to folder
    }

    @Test
    fun theChosenPathComesFirstAndItsFolderJoinsTheSearchPath() {
        val chosen = command($$"""my "é" $(touch canary) tools/claude 🙂""")
        assertEquals(chosen.path to chosen.parent, found(chosen.path))
        assertEquals(false, File(home, "canary").exists())
    }

    @Test
    fun withoutAUsableChoiceTheCommandIsSearched() {
        val plain = File(home, "plain").apply { writeText("") }
        listOf(null, "", "bin/claude", plain.path, home.path, "${home.path}/gone").forEach {
            assertEquals(onPath.path to onPath.parent, found(it), "$it")
        }
    }
}
