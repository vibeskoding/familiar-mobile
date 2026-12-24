package com.vibeskoding.familiar.adapter.cli.probe

import com.vibeskoding.familiar.adapter.cli.sessions.HomeLink
import com.vibeskoding.familiar.core.computer.CommandFinding
import com.vibeskoding.familiar.core.computer.PermissionFinding
import com.vibeskoding.familiar.core.computer.VersionedFeature
import com.vibeskoding.familiar.core.result.getOrNull
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** The check script in a real shell with an empty home folder, where `bin` is on the plain search path. */
class ScriptCliProbeTest {
    private val home: File = createTempDirectory("probe").toFile()

    @AfterTest
    fun remove() {
        home.deleteRecursively()
    }

    private fun program(path: String, body: String = "echo '2.1.357 (Test)'"): File = File(home, path).apply {
        parentFile.mkdirs()
        writeText("#!/bin/sh\n$body\n")
        setExecutable(true)
    }

    private fun settings(text: String) {
        File(home, ".claude").mkdirs()
        File(home, ".claude/settings.json").writeText(text)
    }

    private suspend fun probe(chosen: String? = null) =
        requireNotNull(ScriptCliProbe().probe(HomeLink(home), chosen).getOrNull())

    @Test
    fun aCommandOnThePlainPathIsFoundAndRuns() = runTest {
        val command = program("bin/claude")
        val found = probe()
        assertEquals(CommandFinding.Found(command.path, onPlainPath = true), found.findings.command)
        assertEquals("2.1.357 (Test)", found.findings.versionText)
        assertEquals("/bin/sh", found.findings.shell)
        assertEquals(PermissionFinding(null, allowsEveryCommand = false), found.findings.permission)
        assertEquals(setOf(VersionedFeature.ModeSwitch), found.featuresOff)
    }

    @Test
    fun aCommandOutsideThePlainPathIsFoundByItsFolder() = runTest {
        val command = program(".local/bin/claude")
        assertEquals(CommandFinding.Found(command.path, onPlainPath = false), probe().findings.command)
    }

    @Test
    fun aCommandThatFailsDoesNotRun() = runTest {
        val command = program("bin/claude", "exit 3")
        assertEquals(CommandFinding.DoesNotRun(command.path), probe().findings.command)
    }

    @Test
    fun aChosenPathWithSpacesAndLettersOfOtherAlphabetsWorks() = runTest {
        program("bin/claude")
        val chosen = program("my tools é 中/it's here", "echo 2.1.400")
        val found = probe(chosen.path)
        assertEquals(CommandFinding.Found(chosen.path, onPlainPath = false), found.findings.command)
        assertEquals("2.1.400", found.findings.versionText)
    }

    @Test
    fun aChosenPathThatCannotRunFails() = runTest {
        program("bin/claude")
        val plain = File(home, "notes").apply { writeText("no program") }
        listOf(plain.path, "${home.path}/absent", "bin/claude", home.path).forEach {
            assertEquals(CommandFinding.ChosenNotRunnable(it), probe(it).findings.command, it)
        }
    }

    @Test
    fun aChosenPathIsNeverRunAsShellText() = runTest {
        val marker = File(home, "ran")
        val touch = "touch ${marker.path}"
        probe("""$($touch)'; $touch; '""")
        assertFalse(marker.exists())
    }

    @Test
    fun aBypassModeAndAnOpenShellRuleAreRead() = runTest {
        program("bin/claude")
        settings(
            """
            {
              "permissions": {
                "defaultMode": "bypassPermissions"
              }
            }
            """.trimIndent(),
        )
        assertEquals(PermissionFinding("bypassPermissions", false), probe().findings.permission)
        listOf("Bash", "Bash(*)", "Bash(*:*)").forEach {
            settings("""{"permissions":{"allow":["Read","$it"]}}""")
            assertEquals(PermissionFinding(null, allowsEveryCommand = true), probe().findings.permission, it)
        }
    }

    @Test
    fun narrowRulesAndOtherTextAreNoOpenShell() = runTest {
        program("bin/claude")
        settings(
            """{"env":{"NOTE":"\"Bash\""},"permissions":{"defaultMode":"acceptEdits",""" +
                """"allow":["Bash(ls:*)","BashOutput"],"deny":["Bash"]}}""",
        )
        assertEquals(PermissionFinding("acceptEdits", false), probe().findings.permission)
    }

    @Test
    fun nothingElseOfTheSettingsLeavesTheComputer() = runTest {
        program("bin/claude")
        settings("""{"env":{"KEY":"canary-7f3a"},"apiKeyHelper":"canary-9b1c"}""")
        val link = HomeLink(home)
        var printed = ""
        val spy = object : com.vibeskoding.familiar.host.connection.HostLink by link {
            override suspend fun run(script: String, timeout: kotlin.time.Duration) =
                link.run(script, timeout).also { printed = it.getOrNull()?.stdout.orEmpty() }
        }
        ScriptCliProbe().probe(spy, null)
        assertFalse("canary" in printed, printed)
    }

    @Test
    fun aSettingsFileThatIsNoJsonTellsNothing() = runTest {
        program("bin/claude")
        settings("\u0000 not json [")
        assertEquals(PermissionFinding(null, false), probe().findings.permission)
    }
}
