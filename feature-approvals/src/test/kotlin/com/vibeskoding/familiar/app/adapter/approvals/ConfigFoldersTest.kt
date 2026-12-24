package com.vibeskoding.familiar.app.adapter.approvals

import com.vibeskoding.familiar.adapter.cli.hooks.configFolders
import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.core.result.getOrNull
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import kotlin.io.path.deleteExisting
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** The folders that other features keep closed: the set is complete, or there is none. */
class ConfigFoldersTest {
    private val computer = ShellComputer(settings = null)
    private val home = "${computer.userHome}"
    private val default = "$home/.claude"

    @AfterTest
    fun close() = computer.delete()

    private fun profile(text: String) = computer.userHome.resolve(".profile").writeText(text)

    private fun folders(): Set<String>? = runBlocking { configFolders(computer).getOrNull() }

    @Test
    fun aFolderThatOnlyALoginProfileNamesIsFound() {
        assertEquals(setOf(default), folders())
        profile("echo noise\nexport CLAUDE_CONFIG_DIR=${computer.folder("home/other")}\n")
        assertEquals(setOf(default, "$home/other"), folders())
    }

    @Test
    fun aProfileThatPrintsWithoutALineBreakHidesNothing() {
        profile("printf noise\nexport CLAUDE_CONFIG_DIR=${computer.folder("home/other")}\n")
        assertEquals(setOf(default, "$home/other"), folders())
        profile("printf noise")
        assertEquals(setOf(default), folders())
    }

    @Test
    fun aFolderThatDoesNotExistYetCountsAsItIsNamed() {
        computer.config.deleteExisting()
        assertEquals(setOf(default), folders())
        profile("export CLAUDE_CONFIG_DIR=$home/later\n")
        assertEquals(setOf(default, "$home/later"), folders())
    }

    @Test
    fun aLinkCountsWithItsNameAndItsPlace() {
        val place = computer.folder("home/place")
        Files.createSymbolicLink(computer.userHome.resolve("link"), place)
        profile("export CLAUDE_CONFIG_DIR=$home/link\n")
        assertEquals(setOf(default, "$home/link", "$place"), folders())
        computer.environment["CLAUDE_CONFIG_DIR"] = "$home/link"
        assertEquals(setOf("$home/link", "$place"), folders())
    }

    @Test
    fun aNameInAnotherScriptIsExact() {
        val folder = computer.folder("home/dossier é 日本")
        profile("export CLAUDE_CONFIG_DIR='$folder'\n")
        assertEquals(setOf(default, "$folder"), folders())
    }

    @Test
    fun withoutAnAnswerOfTheLoginShellThereIsNoSet() {
        listOf("exit 0\n", "exec true\n", "export CLAUDE_CONFIG_DIR=relative/folder\n").forEach { text ->
            profile(text)
            assertNotNull(runBlocking { configFolders(computer).errorOrNull() }, text)
        }
    }

    @Test
    fun aPathThatCannotBeToldExactlyIsNoPath() {
        val names = listOf("a\nb", "a\n", "a\tb", "a\u001B[2Kb")
        names.forEach { name ->
            computer.folder("home/$name")
            profile("CLAUDE_CONFIG_DIR='$home/$name'; export CLAUDE_CONFIG_DIR\n")
            assertEquals(null, folders(), "login ${name.map { it.code }}")
            profile("")
            computer.environment["CLAUDE_CONFIG_DIR"] = "$home/$name"
            assertEquals(null, folders(), "connection ${name.map { it.code }}")
            computer.environment.clear()
        }
        // One byte that is not UTF-8.
        profile("CLAUDE_CONFIG_DIR=$home/" + """$(printf '\377'); export CLAUDE_CONFIG_DIR""")
        assertEquals(null, folders())
    }
}
