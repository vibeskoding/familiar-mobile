package com.vibeskoding.familiar.adapter.cli.sessions

import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.session.StartError
import com.vibeskoding.familiar.host.session.StartRequest
import com.vibeskoding.familiar.host.session.StartedSession
import kotlinx.coroutines.test.runTest
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull

private const val STARTED = "0a1b2c3d-0000-4000-8000-000000000001"

/** Writes its folder and every argument into files of their own, then says what `answer` holds. */
private val WRITING_COMMAND = $$"""
    #!/bin/sh
    if [ "$1" = agents ]; then cat "$HOME/list"; exit; fi
    printf %s "$PWD" > "$HOME/folder"
    number=0
    for argument; do printf %s "$argument" > "$HOME/argument$number"; number=$((number + 1)); done
    cat "$HOME/answer"
    [ ! -f "$HOME/fails" ]
""".trimIndent()

/** Runs the real script with a stub command in an empty home folder. */
class CliSessionStarterTest {
    private val home: File = Files.createTempDirectory("start").toFile()
    private val folder = File(home, $$"""it's "a" $(touch canary) folder""").apply { mkdirs() }

    init {
        write("list", """[{"id":"0a1b2c3d","sessionId":"$STARTED","kind":"background","state":"working"}]""")
        write("answer", "backgrounded\nclaude attach 0a1b2c3d\n")
        val command = File(home, "bin/claude")
        command.parentFile.mkdirs()
        command.writeText(WRITING_COMMAND)
        command.setExecutable(true)
    }

    @AfterTest
    fun removeHome() {
        home.deleteRecursively()
    }

    private fun write(name: String, text: String) = File(home, name).writeText(text)

    private fun argument(number: Int): String? = File(home, "argument$number").takeIf { it.exists() }?.readText()

    private suspend fun start(prompt: String, folder: String = this.folder.path, name: String = "") =
        CliSessionStarter.start(HomeLink(home), StartRequest(computerId = 1, folder, prompt, name))

    private fun started(rest: String = "", asksFirst: Boolean = false) =
        Outcome.Success(StartedSession(assertNotNull(SessionId.parse(STARTED).getOrNull()), rest, asksFirst))

    @Test
    fun aPromptArrivesUnchangedAsOneArgumentInTheFolder() = runTest {
        val prompt = $$"""-n '$(touch canary)' `touch canary`
            "é" 🙂 \n


        """
        assertEquals(started(), start(prompt))
        assertEquals(listOf("--bg", "--", prompt, null), List(4, ::argument))
        assertEquals(folder.path, File(home, "folder").readText())
        assertFalse(File(folder, "canary").exists())
        assertFalse(File(home, "canary").exists())
    }

    @Test
    fun aPromptThatIsTooLongForOneArgumentIsCutAndTheRestIsKept() = runTest {
        listOf("é🙂'", "'", "a", "€").forEach { text ->
            val prompt = text.repeat(PROMPT_BYTES)
            val outcome = assertIs<Outcome.Success<StartedSession>>(start(prompt), text)
            assertEquals(prompt, argument(2).orEmpty() + outcome.value.rest)
            assertEquals(text == "a", outcome.value.rest.isEmpty())
        }
    }

    @Test
    fun aNameIsOneArgumentAndABlankOneIsNotPassed() = runTest {
        assertEquals(started(), start("p", name = "-x=\u202E 🙂 'q'"))
        assertEquals(listOf("--bg", "--name=-x= 🙂 'q'", "--", "p"), List(4, ::argument))
        assertEquals(started(), start("p", name = " \u200B "))
        assertEquals("--", argument(1))
    }

    @Test
    fun aSessionThatWaitsForAPersonAtOnceSaysSo() = runTest {
        val row = """{"id":"0a1b2c3d","sessionId":"$STARTED","kind":"background","state":"blocked","""
        write("list", """[$row"waitingFor":"dialog open"}]""")
        assertEquals(started(asksFirst = true), start("p"))
    }

    @Test
    fun nothingStartsWithoutAPromptOrAFolder() = runTest {
        assertEquals(Outcome.Failure(StartError.NoPrompt), start(" \n"))
        assertEquals(Outcome.Failure(StartError.FolderGone), start("p", "${folder.path}/gone"))
        assertEquals(Outcome.Failure(StartError.FolderGone), start("p", ""))
        assertEquals(Outcome.Failure(StartError.FolderGone), start("p", "bin"))
        assertIs<StartError.Refused>(assertIs<Outcome.Failure<StartError>>(start("a\u0000b")).error)
        assertEquals(null, argument(0))
    }

    @Test
    fun aRefusalIsPassedOnInTheWordsOfTheCommand() = runTest {
        write("fails", "")
        write("answer", "This folder is\nnot trusted")
        assertEquals(Outcome.Failure(StartError.Refused("This folder is not trusted")), start("p"))
    }

    @Test
    fun aFolderThatNobodyTrustedIsToldApartFromOtherRefusals() = runTest {
        write("fails", "")
        listOf("Workspace not trusted. Run it in a terminal first.", "error: workspace NOT trusted").forEach {
            write("answer", it)
            assertEquals(Outcome.Failure(StartError.NotTrusted), start("p"), it)
        }
        write("answer", "Workspace not found")
        assertEquals(Outcome.Failure(StartError.Refused("Workspace not found")), start("p"))
    }

    @Test
    fun aStartedSessionThatIsNotListedIsNotGuessed() = runTest {
        write("list", "[]")
        assertEquals(Outcome.Failure(StartError.NotFound), start("p"))
        write("answer", "something else")
        assertEquals(Outcome.Failure(StartError.NotFound), start("p"))
    }
}
