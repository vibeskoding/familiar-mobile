package com.vibeskoding.familiar.app.files

import com.vibeskoding.familiar.adapter.cli.files.CliPlaces
import com.vibeskoding.familiar.core.files.GitMark
import com.vibeskoding.familiar.core.files.NodeKind
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.text.shellQuote
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.files.FileError
import com.vibeskoding.familiar.host.files.GitAnswer
import com.vibeskoding.familiar.host.files.GitReader
import com.vibeskoding.familiar.host.files.Located
import com.vibeskoding.familiar.host.files.ProjectFiles
import com.vibeskoding.familiar.host.files.WINDOW_BYTES
import com.vibeskoding.familiar.host.transport.HostTransport
import com.vibeskoding.familiar.host.transport.ScriptOutput
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.createParentDirectories
import kotlin.io.path.createSymbolicLinkPointingTo
import kotlin.io.path.deleteExisting
import kotlin.io.path.moveTo
import kotlin.io.path.writeBytes
import kotlin.io.path.writeText
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

class ProjectFilesTest {
    @TempDir
    lateinit var folder: Path

    private lateinit var home: Path
    private lateinit var project: Path
    private lateinit var host: LocalHost

    @BeforeTest
    fun prepare() {
        home = folder.toRealPath().resolve("home").createDirectories()
        project = home.resolve("app").createDirectories()
        host = LocalHost(mapOf("HOME" to home.toString(), "CLAUDE_CONFIG_DIR" to home.resolve("agent").toString()))
        put("agent/settings.json")
        put(".claude/projects/a/b.jsonl")
        put(".claude.json")
        put("app/src/main.kt")
    }

    private fun put(path: String, text: String = path): Path =
        home.resolve(path).createParentDirectories().also { it.writeText(text) }

    private fun link(name: String, target: String) =
        project.resolve(name).createSymbolicLinkPointingTo(home.resolve(target))

    private suspend fun open(): ProjectFiles =
        assertNotNull(ProjectFiles.open(host, project.toString(), CliPlaces()).getOrNull())

    private suspend fun locate(path: String) = open().locate(project.resolve(path).toString()).getOrNull()

    @Test
    fun aFileOfTheProjectOpens() = runTest {
        val files = open()
        val found = assertIs<Located.Readable>(files.locate("$project/src/main.kt").getOrNull())
        assertEquals("app/src/main.kt", files.head(found.entry).getOrNull()?.decodeToString())
        assertTrue(found.entry.inProject)
    }

    @Test
    fun noDetourLeadsToTheAgentsFiles() = runTest {
        link("notes.txt", "agent/settings.json")
        link("account.txt", ".claude.json")
        link("folder", "agent")
        put(".claude/familiar/backup/settings.json")
        link("backup.txt", ".claude/familiar/backup/settings.json")
        listOf(
            "notes.txt",
            "account.txt",
            "folder",
            "folder/settings.json",
            "../agent/settings.json",
            "backup.txt",
            "../.claude.json",
        )
            .forEach { assertEquals(Located.Refused, locate(it), it) }
        assertEquals(emptyList(), host.files.reads)
    }

    /** A login shell reads this; the plain connection does not. */
    private fun profile(folder: String) = put(".profile", "export CLAUDE_CONFIG_DIR='$folder'\n")

    @Test
    fun aFolderThatOnlyTheLoginProfileNamesIsProtectedToo() = runTest {
        put("terminal/settings.json")
        link("notes.txt", "terminal/settings.json")
        assertIs<Located.Outside>(locate("notes.txt"))
        profile("$home/terminal")
        assertEquals(Located.Refused, locate("notes.txt"))
        assertEquals(Located.Refused, locate("../agent/settings.json"))
        assertEquals(emptyList(), host.files.reads)
    }

    @Test
    fun nothingOpensWhenTheFolderOfTheTerminalIsUnknown() = runTest {
        profile("no folder")
        val refused = ProjectFiles.open(host, project.toString(), CliPlaces())
        assertIs<FileError.Host>(refused.errorOrNull())
    }

    @Test
    fun aSecretIsNeverRead() = runTest {
        put("app/.env")
        link("harmless.txt", "app/.env")
        assertEquals(Located.Refused, locate(".env"))
        assertEquals(Located.Refused, locate("harmless.txt"))
        assertEquals(emptyList(), host.files.reads)
    }

    @Test
    fun aLinkOutOfTheProjectNamesItsTarget() = runTest {
        put("other/readme.md")
        link("out", "other/readme.md")
        link("in", "app/src/main.kt")
        val outside = assertIs<Located.Outside>(locate("out"))
        assertEquals("$home/other/readme.md", outside.target)
        assertEquals("other/readme.md", open().head(outside.agreed()).getOrNull()?.decodeToString())
        assertIs<Located.Readable>(locate("in"))
        assertIs<Located.Outside>(locate("../.claude/projects/a/b.jsonl"))
    }

    @Test
    fun aMissingFileAndAnUnknownHomeAreErrors() = runTest {
        assertEquals(FileError.NotFound, open().locate("$project/gone").errorOrNull())
        val lost = ProjectFiles.open(LocalHost(emptyMap()), project.toString(), CliPlaces())
        assertIs<FileError.Host>(lost.errorOrNull())
    }

    @Test
    fun aFileThatIsGoneIsNoEmptyFile() = runTest {
        val files = open()
        val entry = assertIs<Located.Readable>(files.locate("$project/src/main.kt").getOrNull()).entry
        assertEquals("app/src/main.kt", files.wholeOf(entry).toList().single().getOrNull()?.decodeToString())
        project.resolve("src/main.kt").deleteExisting()
        assertEquals(listOf(Outcome.Failure(FileError.NotFound)), files.wholeOf(entry).toList())
    }

    @Test
    fun aFolderListsEverythingInOrder() = runTest {
        listOf("b10.txt", "b9.txt", ".hidden", "Zoo/x").forEach { put("app/$it") }
        link("out", "agent")
        ProcessBuilder("mkfifo", project.resolve("pipe").toString()).start().waitFor()
        val files = open()
        val root = assertIs<Located.Readable>(files.locate(project.toString()).getOrNull()).entry
        val nodes = assertNotNull(files.children(root).getOrNull())
        assertEquals(listOf("src", "Zoo", ".hidden", "b9.txt", "b10.txt", "out", "pipe"), nodes.map { it.name })
        assertEquals(NodeKind.Link, nodes.first { it.name == "out" }.kind)
        assertEquals(NodeKind.Special, nodes.last().kind)
        val pipe = assertIs<Located.Readable>(files.locate("$project/pipe").getOrNull()).entry
        assertEquals(FileError.NotAllowed, files.read(pipe, 0L, 1).errorOrNull())
        assertEquals(emptyList(), host.files.reads)
    }

    @Test
    fun aFileComesInWindowsUpToItsEnd() = runTest {
        val bytes = ByteArray(WINDOW_BYTES * 2 + 1) { it.toByte() }
        project.resolve("big").writeBytes(bytes)
        val files = open()
        val big = assertIs<Located.Readable>(files.locate("$project/big").getOrNull()).entry
        val all = files.wholeOf(big).toList().map { assertNotNull(it.getOrNull()) }
        assertEquals(listOf(WINDOW_BYTES, WINDOW_BYTES, 1), all.map { it.size })
        assertContentEquals(bytes, all.reduce(ByteArray::plus))
    }

    private suspend fun ProjectFiles.found(name: String) =
        assertIs<Located.Readable>(locate("$project/$name").getOrNull()).entry

    /** Puts a link to [target] in the place of the file or folder [name]. */
    private fun swap(name: String, target: String) {
        project.resolve(name).toFile().deleteRecursively()
        link(name, target)
    }

    @Test
    fun aLinkPutInPlaceOfAFileIsNotFollowed() = runTest {
        put("app/notes.txt")
        put("app/.env", "KEY=1")
        put("other/readme.md")
        val files = open()
        val notes = files.found("notes.txt")
        listOf("app/.env", "agent/settings.json", "other/readme.md", "app/src/main.kt").forEach { target ->
            swap("notes.txt", target)
            assertEquals(listOf(Outcome.Failure(FileError.Changed)), files.wholeOf(notes).toList(), target)
            assertEquals(FileError.Changed, files.saves.save(notes, byteArrayOf(), "").errorOrNull(), target)
        }
        assertEquals(emptyList(), host.files.reads)
        assertEquals(FileError.Changed, files.read(notes, 0L, 1).errorOrNull())
    }

    @Test
    fun aLinkPutInPlaceOfAFolderIsNotFollowed() = runTest {
        put("agent/main.kt")
        val files = open()
        val source = files.found("src/main.kt")
        swap("src", "agent")
        assertEquals(listOf(Outcome.Failure(FileError.Changed)), files.wholeOf(source).toList())
        assertEquals(FileError.NotAllowed, files.saves.saveBeside(source, byteArrayOf()).errorOrNull())
        assertEquals(emptyList(), host.files.reads)
    }

    @Test
    fun aLinkPutInPlaceWhileTheFileIsReadMakesTheCopyIncomplete() = runTest {
        project.resolve("big").writeBytes(ByteArray(WINDOW_BYTES + 1))
        home.resolve("agent/big").writeBytes(ByteArray(WINDOW_BYTES + 1))
        val files = open()
        val big = files.found("big")
        host.files.beforeRead = { if (host.files.reads.size == 1) swap("big", "agent/big") }
        assertEquals(FileError.Changed, files.wholeOf(big).toList().last().errorOrNull())
    }

    @Test
    fun aFileAtItsPlaceIsStillRead() = runTest {
        put("app/notes.txt", "one")
        val files = open()
        val notes = files.found("notes.txt")
        put("app/notes.txt", "two")
        assertEquals("two", files.wholeOf(notes).toList().single().getOrNull()?.decodeToString())
        assertEquals("two", files.read(notes, 0L, 3).getOrNull()?.decodeToString())
    }

    private suspend fun git(vararg arguments: String) {
        val command = arguments.joinToString(" ") { shellQuote(it).getOrNull().orEmpty() }
        val identity = "-c user.name=t -c user.email=t@example.com -c init.defaultBranch=main"
        val done = host.run("cd '$project' && git $identity $command", 30.seconds).getOrNull()
        assertEquals(0, done?.exitCode, command)
    }

    @Test
    fun gitTellsWhatChanged() = runTest {
        val reader = GitReader(host)
        assertEquals(GitAnswer.NotARepository, reader.status(project.toString()).getOrNull())
        assertEquals(Outcome.Success(null), reader.lastCommit(project.toString()))
        listOf("old name.txt", "gone.txt", ".gitignore").forEach {
            put("app/$it", "out\n$it with enough text to follow")
        }
        git("init", "-q")
        git("add", ".")
        git("commit", "-q", "-m", "First: it's here")
        project.resolve("old name.txt").moveTo(project.resolve("new\nname.txt"))
        git("add", "-A")
        project.resolve("gone.txt").deleteExisting()
        put("app/src/main.kt", "changed")
        put("app/\u4f60 \u597d.txt")
        put("app/out/x.bin")
        val answer = assertIs<GitAnswer.Known>(reader.status("$project/src").getOrNull()).status
        assertEquals(project.toString(), answer.top)
        assertEquals("main", answer.status.branch.name)
        assertEquals(
            mapOf(
                "new\nname.txt" to GitMark.Renamed,
                "gone.txt" to GitMark.Deleted,
                "src/main.kt" to GitMark.Modified,
                "\u4f60 \u597d.txt" to GitMark.Untracked,
            ),
            answer.status.changes.associate { it.path to it.mark },
        )
        assertEquals(GitMark.Ignored, answer.status.markOf("out/x.bin"))
        assertEquals("First: it's here", reader.lastCommit(project.toString()).getOrNull()?.subject)
    }

    @Test
    fun aRepositoryCannotStartAProgram() = runTest {
        git("init", "-q")
        git("config", "core.fsmonitor", "touch '$home/started'; false".replace("'", ""))
        assertIs<GitAnswer.Known>(GitReader(host).status(project.toString()).getOrNull())
        assertTrue(Files.notExists(home.resolve("started")))
    }

    @Test
    fun aSlowAnswerIsNotAnError() = runTest {
        fun answering(outcome: Outcome<ScriptOutput, HostError>) = GitReader(
            object : HostTransport {
                override suspend fun run(script: String, timeout: Duration) = outcome

                override suspend fun close() = Unit
            },
        )
        assertEquals(GitAnswer.TooSlow, answering(Outcome.Failure(HostError.TimedOut)).status("/p").getOrNull())
        val noGit = answering(Outcome.Success(ScriptOutput(4, "", "")))
        assertEquals(GitAnswer.NoGit, noGit.status("/p").getOrNull())
        assertEquals(
            HostError.NotConnected,
            answering(Outcome.Failure(HostError.NotConnected)).status("/p").errorOrNull(),
        )
        assertIs<HostError.Rejected>(GitReader(host).status("/p\u0000").errorOrNull())
    }
}
