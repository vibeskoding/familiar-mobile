package com.vibeskoding.familiar.adapter.cli.sessions

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.host.session.ChangeError
import com.vibeskoding.familiar.host.session.SessionChange
import kotlinx.coroutines.test.runTest
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

private const val SESSION = "0a1b2c3d-0000-4000-8000-000000000001"
private const val JOB = "0a1b2c3d"
private const val OLD_JOB = "ffeeddcc"

/**
 * Writes down every call but the list, and makes `after<word>` the new list; `fails<word>` lets a command fail. As the
 * real command does, `rm` erases the folder of the job with everything in it.
 */
private val STUB_COMMAND = $$"""
    #!/bin/sh
    if [ "$1" = agents ]; then cat "$HOME/list"; exit; fi
    { printf '%s|' "$@"; pwd; } >> "$HOME/calls"
    if [ -f "$HOME/fails$1" ]; then echo "no $1 today"; exit 1; fi
    if [ "$1" = rm ]; then rm -rf "$HOME/.claude/jobs/$2"; fi
    if [ -f "$HOME/during$1" ]; then sh "$HOME/during$1"; fi
    if [ -f "$HOME/after$1" ]; then cat "$HOME/after$1" > "$HOME/list"; fi
    [ "$1" != --resume ] || echo "claude attach $$JOB"
""".trimIndent()

/** Runs the real scripts with a stub command in an empty home folder. */
class CliSessionChangerTest {
    private val home: File = Files.createTempDirectory("change").toFile()
    private val folder = File(home, "it's a folder").apply { mkdirs() }
    private val target = File(home, "other place").apply { mkdirs() }
    private val row = SessionRow(sessionId = SESSION, cwd = folder.path)

    init {
        write("list", "[]")
        write("bin/claude", STUB_COMMAND).setExecutable(true)
        record(JOB)
    }

    @AfterTest
    fun removeHome() {
        home.deleteRecursively()
    }

    private fun write(name: String, text: String): File = File(home, name).apply {
        parentFile.mkdirs()
        writeText(text)
    }

    private fun record(job: String, isolation: String = "none") =
        write(".claude/jobs/$job/state.json", """{"sessionId":"$SESSION","bgIsolation":"$isolation"}""")

    private fun job(more: String, id: String = JOB) =
        """{"id":"$id","sessionId":"$SESSION","kind":"background","cwd":"${folder.path}"$more}"""

    private fun called(): List<String> = File(home, "calls").takeIf { it.exists() }?.readLines().orEmpty()

    private suspend fun change(change: SessionChange, row: SessionRow = this.row) =
        CliSessionChanger.change(HomeLink(home), row, change)

    private fun failure(error: ChangeError) = Outcome.Failure(error)

    private fun words(): List<String> = called().map { it.substringBeforeLast('|') }

    @Test
    fun aRunningJobIsStoppedAndThatIsSeenOnTheList() = runTest {
        write("list", "[${job(""","pid":7,"status":"busy"""")}]")
        write("afterstop", "[${job(""","state":"stopped"""")}]")
        assertEquals(Outcome.Success(Unit), change(SessionChange.Stop))
        assertEquals(failure(ChangeError.NotRunning), change(SessionChange.Stop))
        assertEquals(listOf("stop|$JOB"), words())
    }

    @Test
    fun aJobThatDoesNotEndIsToldApart() = runTest {
        write("list", "[${job(""","pid":7""")}]")
        assertEquals(failure(ChangeError.NotStopped), change(SessionChange.Stop))
        write("failsstop", "")
        assertEquals(failure(ChangeError.Refused("no stop today")), change(SessionChange.Stop))
    }

    @Test
    fun onlyARunningJobIsRestarted() = runTest {
        assertEquals(failure(ChangeError.NotRunning), change(SessionChange.Restart))
        write("list", "[${job(""","pid":7""")}]")
        assertEquals(Outcome.Success(Unit), change(SessionChange.Restart))
        assertEquals(listOf("respawn|$JOB"), words())
    }

    @Test
    fun aDismissedSessionLosesEveryJob() = runTest {
        record(OLD_JOB)
        write("list", "[${job(""","pid":7,"status":"idle"""")},${job(""","state":"done"""", OLD_JOB)}]")
        write("afterstop", "[${job("")},${job("", OLD_JOB)}]")
        assertEquals(Outcome.Success(Unit), change(SessionChange.Dismiss()))
        assertEquals(listOf("stop|$JOB", "rm|$JOB", "rm|$OLD_JOB"), words())
    }

    @Test
    fun aJobThatMayHaveAWorktreeIsNeverRemoved() = runTest {
        write("list", "[${job("")},${job("", OLD_JOB)}]")
        listOf("worktree", "", "None").forEach { isolation ->
            record(OLD_JOB, isolation)
            assertEquals(failure(ChangeError.OwnWorktree), change(SessionChange.Dismiss()), isolation)
        }
        File(home, ".claude/jobs/$OLD_JOB/state.json").delete()
        assertEquals(failure(ChangeError.OwnWorktree), change(SessionChange.Dismiss()))
        assertEquals(emptyList(), called())
    }

    @Test
    fun aJobThatIsNotRemovedIsNotStoppedEither() = runTest {
        record(JOB, isolation = "worktree")
        write("list", "[${job(""","pid":7,"status":"idle"""")}]")
        write("afterstop", "[${job("")}]")
        assertEquals(failure(ChangeError.OwnWorktree), change(SessionChange.Dismiss()))
        assertEquals(emptyList(), called())
    }

    @Test
    fun aSessionThatWorksOrIsHeldElsewhereIsLeftAlone() = runTest {
        val changes = listOf(SessionChange.Rename("n"), SessionChange.Move(target.path))
        write("list", "[${job(""","pid":7,"status":"busy"""")}]")
        (changes + SessionChange.Dismiss()).forEach { assertEquals(failure(ChangeError.Busy), change(it)) }
        write("list", """[{"sessionId":"$SESSION","kind":"interactive","pid":7}]""")
        changes.forEach { assertEquals(failure(ChangeError.HeldElsewhere), change(it)) }
        assertEquals(emptyList(), called())
    }

    @Test
    fun aSavedSessionIsRenamedAndIsASavedOneAgain() = runTest {
        val name = """-n 'x' "é" 🙂"""
        write("after--resume", "[${job(""","pid":7,"status":"busy","name":"-n 'x' \"é\" 🙂"""")}]")
        write("afterstop", "[${job("")}]")
        assertEquals(Outcome.Success(Unit), change(SessionChange.Rename(name + "\u202E")))
        assertEquals(listOf("--resume|$SESSION|--bg|--|/rename $name", "stop|$JOB", "rm|$JOB"), words())
        assertEquals(folder.path, called().first().substringAfterLast('|'))
    }

    @Test
    fun anIdleJobIsStoppedBeforeItIsRenamedAndKept() = runTest {
        write("list", "[${job(""","pid":7,"status":"idle"""")}]")
        write("afterstop", "[${job("")}]")
        write("after--resume", "[${job(""","pid":8,"name":"n"""")}]")
        assertEquals(Outcome.Success(Unit), change(SessionChange.Rename("n")))
        assertEquals(listOf("stop", "--resume"), words().map { it.substringBefore('|') })
    }

    private fun scratch(job: String, name: String = "notes.txt"): File = write(".claude/jobs/$job/tmp/$name", "kept")

    @Test
    fun aRenameNeverErasesAnOlderJobOfTheSession() = runTest {
        record(OLD_JOB)
        val kept = scratch(OLD_JOB)
        val old = job(""","state":"done","startedAt":1""", OLD_JOB)
        write("list", "[${job(""","pid":7,"status":"idle","startedAt":2""")},$old]")
        write("afterstop", "[${job(""","startedAt":2""")},$old]")
        write("after--resume", "[${job(""","pid":8,"name":"n","startedAt":3""")},$old]")
        assertEquals(Outcome.Success(Unit), change(SessionChange.Rename("n")))
        assertEquals(listOf("stop", "--resume"), words().map { it.substringBefore('|') })
        assertEquals(true, kept.exists())
    }

    @Test
    fun aMoveNeverErasesAnOlderJobOfTheSession() = runTest {
        record(OLD_JOB)
        val kept = scratch(OLD_JOB)
        val old = job(""","state":"done","startedAt":1""", OLD_JOB)
        val moved = job(""","pid":8,"startedAt":3""").replace(folder.path, target.path)
        write("list", "[${job(""","startedAt":2""")},$old]")
        write("after--resume", "[$moved,$old]")
        assertEquals(Outcome.Success(Unit), change(SessionChange.Move(target.path)))
        assertEquals(listOf("--resume"), words().map { it.substringBefore('|') })
        assertEquals(true, kept.exists())
    }

    /** An older job may carry the name already; only what the list shows for the session counts. */
    @Test
    fun aNameThatOnlyAnOlderJobCarriesIsNotCalledDone() = runTest {
        record(OLD_JOB)
        val old = job(""","state":"done","name":"n","startedAt":1""", OLD_JOB)
        write("list", "[${job(""","name":"m","startedAt":2""")},$old]")
        assertEquals(failure(ChangeError.NotSeen), change(SessionChange.Rename("n")))
    }

    @Test
    fun aDismissErasesNoScratchFileBeforeThePersonAgreed() = runTest {
        val kept = listOf(scratch(JOB), scratch(JOB, "deep/er/line\nbreak"))
        write("list", "[${job(""","pid":7,"status":"idle"""")}]")
        write("afterstop", "[${job("")}]")
        assertEquals(failure(ChangeError.ScratchFiles(2)), change(SessionChange.Dismiss()))
        assertEquals(failure(ChangeError.ScratchFiles(2)), change(SessionChange.Dismiss(confirmedFiles = 1)))
        assertEquals(emptyList(), called())
        assertEquals(listOf(true, true), kept.map { it.exists() })
        assertEquals(Outcome.Success(Unit), change(SessionChange.Dismiss(confirmedFiles = 2)))
        assertEquals(listOf("stop|$JOB", "rm|$JOB"), words())
        assertEquals(listOf(false, false), kept.map { it.exists() })
    }

    @Test
    fun aScratchFileWrittenWhileTheJobStopsKeepsTheJob() = runTest {
        write("list", "[${job(""","pid":7,"status":"idle"""")}]")
        write("afterstop", "[${job("")}]")
        val late = """"${'$'}HOME/.claude/jobs/$JOB/tmp""""
        write("duringstop", "mkdir -p $late && : > $late/late")
        assertEquals(failure(ChangeError.ScratchFiles(1)), change(SessionChange.Dismiss()))
        assertEquals(listOf("stop|$JOB"), words())
    }

    @Test
    fun theScratchFilesOfEveryJobAreCounted() = runTest {
        write("list", "[${job("")},${job("", OLD_JOB)}]")
        record(OLD_JOB)
        File(home, ".claude/jobs/$JOB/tmp/empty/folders").mkdirs()
        assertEquals(Outcome.Success(0), CliScratchReader.count(HomeLink(home), row))
        scratch(JOB)
        scratch(OLD_JOB)
        scratch(OLD_JOB, "it's \$(x)")
        assertEquals(Outcome.Success(3), CliScratchReader.count(HomeLink(home), row))
        assertEquals(emptyList(), called())
    }

    @Test
    fun aScratchFolderThatCannotBeReadKeepsTheJob() = runTest {
        val closed = scratch(JOB, "closed/inside").parentFile
        write("list", "[${job("")}]")
        closed.setReadable(false)
        try {
            assertIs<ChangeError.Refused>(
                assertIs<Outcome.Failure<ChangeError>>(change(SessionChange.Dismiss(confirmedFiles = 9))).error,
            )
            assertEquals(emptyList(), called())
        } finally {
            closed.setReadable(true)
        }
    }

    @Test
    fun aNameWithoutAVisibleCharacterIsRefused() = runTest {
        listOf("", " \n", "\u200B").forEach {
            assertEquals(failure(ChangeError.NoName), change(SessionChange.Rename(it)))
        }
        assertEquals(emptyList(), called())
    }

    @Test
    fun aChangeThatTheListNeverShowsIsNotCalledDone() = runTest {
        write("after--resume", "[${job(""","pid":7,"status":"idle","name":"other"""")}]")
        write("afterstop", "[${job("")}]")
        assertEquals(failure(ChangeError.NotSeen), change(SessionChange.Rename("n")))
        assertEquals(listOf("--resume", "stop", "rm"), words().map { it.substringBefore('|') })
    }

    @Test
    fun aSessionMovesToTheFolder() = runTest {
        val moved = job(""","pid":7""").replace(folder.path, target.path)
        write("after--resume", "[$moved]")
        write("afterstop", "[${job("")}]")
        assertEquals(Outcome.Success(Unit), change(SessionChange.Move(target.path + "/")))
        assertEquals("--resume|$SESSION|--bg|--|/cd ${target.path}/", words().first())
    }

    @Test
    fun aMoveIntoAFolderThatAsksForTrustLeavesTheJobAlone() = runTest {
        val moved = job(""","pid":7,"waitingFor":"dialog open"""").replace(folder.path, target.path)
        write("after--resume", "[$moved]")
        assertEquals(failure(ChangeError.AsksFirst), change(SessionChange.Move(target.path)))
        assertEquals(1, called().size)
    }

    @Test
    fun aMoveToWhereItIsOrToNowhereRunsNothing() = runTest {
        assertEquals(Outcome.Success(Unit), change(SessionChange.Move(folder.path)))
        listOf("${home.path}/gone", "relative", "").forEach {
            assertEquals(failure(ChangeError.FolderGone), change(SessionChange.Move(it)))
        }
        assertIs<ChangeError.Refused>(
            assertIs<Outcome.Failure<ChangeError>>(change(SessionChange.Move("${target.path}\n/cd"))).error,
        )
        assertEquals(failure(ChangeError.FolderGone), change(SessionChange.Rename("n"), row.copy(cwd = "/gone")))
        assertEquals(emptyList(), called())
    }
}
