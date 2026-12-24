package com.vibeskoding.familiar.app.files

import com.vibeskoding.familiar.core.files.AgentPlaces
import com.vibeskoding.familiar.core.files.ChangeSize
import com.vibeskoding.familiar.core.files.GitChange
import com.vibeskoding.familiar.core.files.GitMark
import com.vibeskoding.familiar.core.files.PathRules
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.files.ChangeDiff
import com.vibeskoding.familiar.host.files.GitAnswer
import com.vibeskoding.familiar.host.files.GitReader
import com.vibeskoding.familiar.host.files.LocatedChange
import com.vibeskoding.familiar.host.files.ProjectChanges
import com.vibeskoding.familiar.host.transport.HostTransport
import com.vibeskoding.familiar.host.transport.ScriptOutput
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.FileTime
import kotlin.io.path.createDirectories
import kotlin.io.path.createSymbolicLinkPointingTo
import kotlin.io.path.deleteExisting
import kotlin.io.path.moveTo
import kotlin.io.path.setLastModifiedTime
import kotlin.io.path.writeBytes
import kotlin.io.path.writeText
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private const val STRANGE = "a *[b]\u4f60 'q'.txt"

class ProjectChangesTest {
    @TempDir
    lateinit var folder: Path

    private lateinit var home: Path
    private lateinit var repository: LocalRepository
    private lateinit var host: LocalHost

    @BeforeTest
    fun prepare() {
        home = folder.toRealPath()
        host = LocalHost(mapOf("HOME" to home.toString()))
        repository = LocalRepository(host, home.resolve("app").createDirectories())
    }

    private fun changesIn(project: Path = repository.folder) =
        ProjectChanges(GitReader(host), PathRules(project.toString(), AgentPlaces(setOf("$home/app/agent"), ".a.json")))

    private suspend fun ProjectChanges.diffOf(change: GitChange): ChangeDiff? {
        val found = assertIs<LocatedChange.Readable>(locate(repository.folder.toString(), change))
        return diff(found.change).getOrNull()
    }

    private suspend fun textOf(path: String): String =
        assertIs<ChangeDiff.Text>(changesIn().diffOf(GitChange(path, GitMark.Modified))).diff

    @Test
    fun aDiffIsTheOneOfGit() = runTest {
        repository.git("init", "-q")
        listOf("a.txt", STRANGE, "staged.txt", "gone.txt").forEach { repository.put(it, "one\ntwo\n") }
        repository.commitAll()
        repository.put("a.txt", "one\r\n2\nthree")
        repository.put(STRANGE, "one\n@@ no hunk\n")
        repository.put("a b.txt", "a pattern would find this one")
        listOf("a.txt", STRANGE).forEach { path ->
            val expected = repository.git("--literal-pathspecs", "-c", "core.quotePath=false", "diff", "--", path)
            assertEquals(expected, textOf(path), path)
        }
        repository.put("staged.txt", "new\n")
        repository.git("add", "staged.txt")
        assertTrue("+new" in textOf("staged.txt"))
        repository.folder.resolve("gone.txt").deleteExisting()
        assertTrue("-one\n-two\n" in textOf("gone.txt"))
    }

    @Test
    fun aRenamedFileIsComparedWithItsOldSelf() = runTest {
        repository.git("init", "-q")
        val lines = List(20) { "line $it" }
        repository.put("old.txt", lines.joinToString("\n"))
        repository.put("same.txt", "nothing changes in here, only the name of it")
        repository.commitAll()
        repository.folder.resolve("old.txt").moveTo(repository.folder.resolve("new.txt"))
        repository.folder.resolve("same.txt").moveTo(repository.folder.resolve("moved.txt"))
        repository.put("new.txt", (lines + "more").joinToString("\n"))
        repository.git("add", "-A")
        val renamed = changesIn().diffOf(GitChange("new.txt", GitMark.Renamed, "old.txt"))
        assertTrue("rename from old.txt" in assertIs<ChangeDiff.Text>(renamed).diff)
        assertEquals(ChangeDiff.NoLines, changesIn().diffOf(GitChange("moved.txt", GitMark.Renamed, "same.txt")))
        assertEquals(
            mapOf("new.txt" to ChangeSize.Lines(2, 1), "moved.txt" to ChangeSize.Lines(0, 0)),
            changesIn().counts().getOrNull(),
        )
    }

    @Test
    fun aBinaryFileTellsBothSizes() = runTest {
        repository.git("init", "-q")
        repository.folder.resolve("a.bin").writeBytes(ByteArray(10))
        repository.folder.resolve("gone.bin").writeBytes(ByteArray(3))
        repository.commitAll()
        repository.folder.resolve("a.bin").writeBytes(ByteArray(12))
        repository.folder.resolve("gone.bin").deleteExisting()
        repository.folder.resolve("new.bin").writeBytes(ByteArray(4))
        repository.git("add", "new.bin")
        val changes = changesIn()
        assertEquals(ChangeDiff.Binary(10, 12), changes.diffOf(GitChange("a.bin", GitMark.Modified)))
        assertEquals(ChangeDiff.Binary(3, null), changes.diffOf(GitChange("gone.bin", GitMark.Deleted)))
        assertEquals(ChangeDiff.Binary(null, 4), changes.diffOf(GitChange("new.bin", GitMark.Added)))
        assertEquals(listOf<ChangeSize>(ChangeSize.Binary), changes.counts().getOrNull().orEmpty().values.distinct())
    }

    @Test
    fun aRepositoryWithoutACommitComparesWithNothing() = runTest {
        repository.git("init", "-q")
        repository.put("a.txt", "one\n")
        repository.git("add", "a.txt")
        assertTrue("+one" in textOf("a.txt"))
        assertEquals(mapOf<String, ChangeSize>("a.txt" to ChangeSize.Lines(1, 0)), changesIn().counts().getOrNull())
    }

    @Test
    fun aLargeDiffIsCutAtAWholeLine() = runTest {
        repository.git("init", "-q")
        repository.put("a.txt", "x\n")
        repository.commitAll()
        repository.put("a.txt", "0123456789\n".repeat(200_000))
        val cut = assertIs<ChangeDiff.Text>(changesIn().diffOf(GitChange("a.txt", GitMark.Modified)))
        assertEquals(false, cut.complete)
        assertTrue(cut.diff.endsWith("+0123456789\n"))
    }

    @Test
    fun secretsAndFilesOfTheAgentAreRefused() {
        val top = repository.folder.toString()
        listOf(
            GitChange(".env", GitMark.Modified),
            GitChange("deep/id_rsa", GitMark.Deleted),
            GitChange("agent/settings.json", GitMark.Modified),
            GitChange("notes.txt", GitMark.Renamed, oldPath = ".env"),
            GitChange(".env", GitMark.Renamed, oldPath = "notes.txt"),
        ).forEach { assertEquals(LocatedChange.Refused, changesIn().locate(top, it), it.toString()) }
        assertIs<LocatedChange.Readable>(changesIn().locate(top, GitChange(".env.example", GitMark.Modified)))
    }

    @Test
    fun aFileBesideTheProjectWaitsForThePerson() = runTest {
        repository.git("init", "-q")
        repository.put("other/a.txt", "one\n")
        repository.commitAll()
        repository.put("other/a.txt", "two\n")
        val inner = changesIn(repository.folder.resolve("inner").createDirectories())
        val answer = assertIs<GitAnswer.Known>(inner.list().getOrNull()).status
        val found = assertIs<LocatedChange.Outside>(inner.locate(answer.top, answer.status.changes.single()))
        assertEquals("${repository.folder}/other/a.txt", found.target)
        assertTrue("+two" in assertIs<ChangeDiff.Text>(inner.diff(found.agreed()).getOrNull()).diff)
        val moved = GitChange("inner/a.txt", GitMark.Renamed, oldPath = "other/a.txt")
        assertIs<LocatedChange.Outside>(inner.locate(answer.top, moved))
    }

    @Test
    fun aLinkShowsItsTargetAndNotItsContent() = runTest {
        repository.git("init", "-q")
        repository.put("a.txt", "one\n")
        repository.commitAll()
        home.resolve("secret").toFile().writeText("KEY=1")
        repository.folder.resolve("a.txt").deleteExisting()
        repository.folder.resolve("a.txt").createSymbolicLinkPointingTo(home.resolve("secret"))
        val diff = textOf("a.txt")
        assertTrue("+$home/secret" in diff)
        assertTrue("KEY" !in diff)
    }

    /** The name of the second filter would split `git -c name=value` in the wrong place. */
    @Test
    fun aRepositoryStartsNoProgram() = runTest {
        val started = home.resolve("started")
        repository.git("init", "-q")
        val attributes = listOf("*.txt filter=x diff=x", "*.md filter=y=z", "*.csv filter=p", "").joinToString("\n")
        repository.put(".gitattributes", attributes)
        listOf("a.txt", "b.md", "c.csv").forEach { repository.put(it, "one\n") }
        repository.commitAll()
        repository.put("included", """[filter "x"]""" + "\nclean = touch '$started'; cat\n")
        repository.git("config", "include.path", "../included")
        repository.git("config", "filter.y=z.clean", "touch '$started'; cat")
        repository.git("config", "filter.y=z.required", "true")
        repository.git("config", "filter.p.process", "touch '$started'")
        repository.git("config", "diff.x.textconv", "touch '$started'; cat")
        repository.git("config", "diff.x.command", "touch '$started'")
        repository.git("config", "diff.external", "touch '$started'")
        listOf("a.txt", "b.md", "c.csv").forEach { repository.put(it, "two\n") }
        val changes = changesIn()
        val found = assertIs<GitAnswer.Known>(changes.list().getOrNull()).status.status.changes
        assertEquals(setOf("a.txt", "b.md", "c.csv", "included"), found.map { it.path }.toSet())
        listOf("a.txt", "b.md", "c.csv").forEach { assertTrue("+two" in textOf(it), it) }
        assertEquals(3, changes.counts().getOrNull()?.size)
        assertTrue(Files.notExists(started))
        host.run("cd '${repository.folder}' && git status", 30.seconds)
        assertTrue(Files.exists(started), "the trap has to work")
    }

    /** Git writes its index after a diff that found a touched file unchanged, and tells a hook about it. */
    @Test
    fun aHookOfTheRepositoryIsNotStarted() = runTest {
        val started = home.resolve("started")
        repository.git("init", "-q")
        val file = repository.put("a.txt", "one\n")
        repository.commitAll()
        val hook = repository.put(".git/hooks/post-index-change", "#!/bin/sh\ntouch '$started'\n")
        hook.toFile().setExecutable(true)
        file.setLastModifiedTime(FileTime.fromMillis(1))
        val changes = changesIn()
        assertEquals(ChangeDiff.NoLines, changes.diffOf(GitChange("a.txt", GitMark.Modified)))
        assertEquals(emptyMap(), changes.counts().getOrNull())
        assertIs<GitAnswer.Known>(changes.list().getOrNull())
        assertTrue(Files.notExists(started))
        repository.git("diff")
        assertTrue(Files.exists(started), "the trap has to work")
    }

    private fun program(name: String, script: String): String =
        home.resolve(name).also { it.writeText("#!/bin/sh\n$script\n") }
            .also { it.toFile().setExecutable(true) }.toString()

    /** Git asks the program of the configuration only about a commit that has a signature. */
    @Test
    fun aSignedCommitStartsNoProgram() = runTest {
        val started = home.resolve("started")
        val signature = "'-----BEGIN PGP SIGNATURE-----' '' 'x' '-----END PGP SIGNATURE-----'"
        val signs = program("signs", "cat >/dev/null; echo '[GNUPG:] SIG_CREATED ' >&2; printf '%s\\n' $signature")
        repository.git("init", "-q")
        repository.git("config", "gpg.program", signs)
        repository.put("a.txt", "one\n")
        repository.git("add", ".")
        repository.git("commit", "-q", "-S", "-m", "Signed")
        repository.git("config", "gpg.program", program("trap", "touch '$started'"))
        repository.git("config", "log.showSignature", "true")
        assertEquals("Signed", GitReader(host).lastCommit(repository.folder.toString()).getOrNull()?.subject)
        assertTrue(Files.notExists(started))
        host.run("cd '${repository.folder}' && git log -1", 30.seconds)
        assertTrue(Files.exists(started), "the trap has to work")
    }

    /** The work tree of the first repository is a folder that has a repository, and a filter, of its own. */
    @Test
    fun aRepositoryInTheWorkTreeOfAnotherStartsNoProgram() = runTest {
        val started = home.resolve("started")
        val inner = LocalRepository(host, home.resolve("inner").createDirectories())
        inner.git("init", "-q")
        inner.put(".gitattributes", "*.txt filter=x\n")
        inner.put("a.txt", "one\n")
        inner.commitAll()
        inner.git("config", "filter.x.clean", "touch '$started'; cat")
        inner.put("a.txt", "two\n")
        repository.git("init", "-q")
        repository.git("config", "core.worktree", inner.folder.toString())
        val changes = changesIn()
        val found = assertIs<GitAnswer.Known>(changes.list().getOrNull()).status
        assertEquals(inner.folder.toString(), found.top)
        val outside = assertIs<LocatedChange.Outside>(changes.locate(found.top, GitChange("a.txt", GitMark.Modified)))
        changes.diff(outside.agreed())
        changes.counts()
        assertTrue(Files.notExists(started))
        inner.git("diff")
        assertTrue(Files.exists(started), "the trap has to work")
    }

    /** The rules allowed the file; they never saw what a folder of the same name holds. */
    @Test
    fun aFileThatIsOrWasAFolderShowsNothingOfWhatTheFolderHolds() = runTest {
        repository.git("init", "-q")
        repository.put("was/.env", "KEY=1\n")
        repository.put("now", "text\n")
        repository.commitAll()
        repository.folder.resolve("was").toFile().deleteRecursively()
        repository.folder.resolve("now").deleteExisting()
        repository.put("was", "text\n")
        repository.put("now/.env", "KEY=2\n")
        repository.git("add", "-A")
        val both = GitChange("was", GitMark.Renamed, oldPath = "now")
        val diffs = listOf(textOf("was"), textOf("now"), changesIn().diffOf(both).toString())
        assertTrue(diffs.none { "KEY" in it || ".env" in it }, diffs.toString())
        assertTrue("+text" in diffs[0])
        assertTrue("-text" in diffs[1])
    }

    @Test
    fun aFailureIsNotAnEmptyDiff() = runTest {
        repository.git("init", "-q")
        repository.put("a.txt", "one\n")
        repository.commitAll()
        repository.folder.resolve(".git/index").toFile().writeText("broken")
        val readable = assertIs<LocatedChange.Readable>(
            changesIn().locate(repository.folder.toString(), GitChange("a.txt", GitMark.Modified)),
        )
        assertIs<HostError.Failed>(changesIn().diff(readable.change).errorOrNull())
        val oldGit = object : HostTransport {
            override suspend fun run(script: String, timeout: Duration) = Outcome.Success(ScriptOutput(6, "", ""))

            override suspend fun close() = Unit
        }
        assertIs<HostError.Rejected>(GitReader(oldGit).status("/p").errorOrNull())
    }
}
