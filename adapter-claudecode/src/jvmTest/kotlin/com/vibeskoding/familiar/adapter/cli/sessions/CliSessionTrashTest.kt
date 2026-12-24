package com.vibeskoding.familiar.adapter.cli.sessions

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.DeletePlan
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.session.TrashEntry
import com.vibeskoding.familiar.core.session.TrashKind
import com.vibeskoding.familiar.host.session.ChangeError
import com.vibeskoding.familiar.host.session.SessionChange
import kotlinx.coroutines.test.runTest
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val SESSION = "0a1b2c3d-0000-4000-8000-000000000001"
private const val OTHER = "0a1b2c3d-0000-4000-8000-000000000002"
private const val JOB = "0a1b2c3d"

/** The most of a job record that is read. */
private const val RECORD_LIMIT = 262_144

/** Quotes, a line break and an emoji, none of which may break the manifest. */
private val TITLE = """
    Fix "the" parser
    FAMILIAR_MANIFEST 😀
""".trimIndent()

/**
 * The command as version 2.1.357 behaves: a job is listed only while its folder is in `jobs`, `rm` erases that folder
 * with everything in it, and refuses a job it does not find. `stop` ends the process of a row. Every call but the list
 * is written down.
 */
private val STUB_COMMAND = $$"""
    #!/bin/sh
    jobs=$HOME/.claude/jobs
    if [ "$1" = agents ]; then
      out=
      for row in "$HOME"/rows/*; do
        [ -f "$row" ] || continue
        id=$(sed -n 's/.*"id":"\([0-9a-f]*\)".*/\1/p' "$row")
        if [ -n "$id" ] && [ ! -d "$jobs/$id" ]; then continue; fi
        out="$out${out:+,}$(cat "$row")"
      done
      echo "[$out]"
      exit
    fi
    echo "$1 $2" >> "$HOME/calls"
    [ -d "$jobs/$2" ] || { echo "No session matching $2"; exit 1; }
    case $1 in
      stop) for row in "$HOME"/rows/*; do
          grep -q "\"id\":\"$2\"" "$row" && sed 's/"pid":[0-9]*,//' "$row" > "$HOME/now" && mv "$HOME/now" "$row"
        done; true ;;
      rm) rm -r "$jobs/$2" ;;
    esac
""".trimIndent()

/** Cannot move the folder of the session, after something new was written where the conversation was. */
private val STUCK_MOVE = $$"""
    #!/bin/sh
    case $1 in projects/-w-app/$${SESSION}) exit 1 ;; esac
    /bin/mv "$@" || exit
    case $1 in projects/-w-app/$${SESSION}.jsonl) echo newer > "$1" ;; esac
""".trimIndent()

/** Runs the real scripts in an empty home folder, with the files a session leaves there. */
class CliSessionTrashTest {
    private val home: File = Files.createTempDirectory("trash").toFile()
    private val config = File(home, ".claude")
    private val folder = File(home, "it's a folder").apply { mkdirs() }
    private val row = SessionRow(sessionId = SESSION, cwd = folder.path)
    private val link = HomeLink(home)

    private val files = listOf(
        "projects/-w-app/$SESSION.jsonl",
        "projects/-w-app/$SESSION/subagents/agent-a1.jsonl",
        "jobs/$JOB/state.json",
        "jobs/$JOB/tmp/scratch",
        "session-env/$SESSION/env",
        "file-history/$SESSION/one@v1",
        "tasks/$SESSION/1.json",
    )
    private val kept = listOf("projects/-w-app/$OTHER.jsonl", "history.jsonl", "jobs/ffeeddcc/state.json")

    init {
        list()
        File(home, "bin").mkdirs()
        File(home, "bin/claude").apply { writeText(STUB_COMMAND) }.setExecutable(true)
        (files + kept).forEach { write(it, "content of $it") }
        write("jobs/$JOB/state.json", """{"sessionId":"$SESSION","bgIsolation":"none"}""")
        write("jobs/ffeeddcc/state.json", """{"sessionId":"$OTHER"}""")
    }

    @AfterTest
    fun removeHome() {
        home.deleteRecursively()
    }

    private fun write(path: String, text: String) = File(config, path).apply {
        parentFile.mkdirs()
        writeText(text)
    }

    /** A listed job whose record names no session that can be read stays where it is, so the plan has to say so. */
    @Test
    fun aListedJobWhoseRecordCannotBeReadIsNamedAsLeftBehind() = runTest {
        list(jobRow(JOB, SESSION))
        val confirmed = planned()
        assertEquals(emptySet(), confirmed.jobsLeft)
        val tooLarge = """{"sessionId":"$SESSION","note":"${"x".repeat(RECORD_LIMIT)}"}"""
        listOf(tooLarge, "not json", null).forEach { record ->
            val file = File(config, "jobs/$JOB/state.json")
            if (record == null) file.delete() else file.writeText(record)
            assertEquals(setOf(JOB), planned().jobsLeft)
            // The question said nothing of it, so nothing is moved before the person saw that.
            assertEquals(failure(ChangeError.PlanGrew), delete(confirmed))
        }
        assertEquals(Outcome.Success(Unit), delete(planned()))
        assertEquals(true, File(config, "jobs/$JOB/tmp/scratch").exists())
        assertEquals(false, File(config, "projects/-w-app/$SESSION.jsonl").exists())
        assertEquals(emptyList(), calls())
    }

    private fun contents(): Map<String, String?> =
        (files + kept).associateWith { path -> File(config, path).takeIf { it.exists() }?.readText() }

    private suspend fun planned(): DeletePlan = checkNotNull(CliSessionTrash.plan(link, row).getOrNull())

    private suspend fun delete(confirmed: DeletePlan, title: String = TITLE) =
        CliSessionChanger.change(link, row, SessionChange.Delete(confirmed, title))

    private suspend fun entries(): List<TrashEntry> = checkNotNull(CliSessionTrash.entries(link).getOrNull())

    private fun failure(error: ChangeError) = Outcome.Failure(error)

    private fun jobRow(id: String, session: String, pid: Int? = null) =
        """{"id":"$id",${pid?.let { "\"pid\":$it," }.orEmpty()}"sessionId":"$session","kind":"background",""" +
            """"state":"done","cwd":"${folder.path}"}"""

    private fun list(vararg rows: String) {
        val folder = File(home, "rows")
        folder.deleteRecursively()
        folder.mkdirs()
        rows.forEachIndexed { index, row -> File(folder, "$index").writeText(row) }
    }

    private suspend fun listed(): List<String?> =
        checkNotNull(SessionJobs(link, SESSION).rows().getOrNull()).map { it.id }

    private fun calls(): List<String> = File(home, "calls").takeIf { it.exists() }?.readLines().orEmpty()

    private fun program(name: String, text: String) = File(home, "bin/$name").apply { writeText(text) }
        .setExecutable(true)

    @Test
    fun aDeleteThatIsGivenUpLeavesTheJobWhereItIs() = runTest {
        list(jobRow(JOB, SESSION))
        val seen = planned()
        val confirmed = seen.copy(items = seen.items.filter { it.item.kind != TrashKind.Tasks })

        assertEquals(failure(ChangeError.PlanGrew), delete(confirmed))
        assertEquals(emptyList(), calls())
        assertTrue(File(config, "jobs/$JOB/tmp/scratch").exists())
    }

    @Test
    fun onlyARecordThatNamesTheSessionAtItsTopMakesAJobOfIt() = runTest {
        write("jobs/aaaaaaaa/state.json", """{"sessionId":"$OTHER","resumeSessionId":"$SESSION"}""")
        write("jobs/bbbbbbbb/state.json", """{"sessionId":"$OTHER","last":{"sessionId":"$SESSION"}}""")
        write("jobs/cccccccc/state.json", """{"resumeSessionId":"$SESSION"}""")
        write("jobs/dddddddd/state.json", """not a record "sessionId":"$SESSION" """)
        list(jobRow("eeeeeeee", SESSION))
        write("jobs/eeeeeeee/state.json", """{"sessionId":"$OTHER"}""")

        val jobs = planned().items.filter { it.item.kind == TrashKind.Job }.map { it.item.path }

        assertEquals(listOf("jobs/$JOB", "jobs/cccccccc"), jobs)
    }

    @Test
    fun aJobThatRunsForAnotherSessionIsNotMoved() = runTest {
        val confirmed = planned()
        list(jobRow(JOB, OTHER, pid = 7))

        assertEquals(failure(ChangeError.Busy), delete(confirmed))
        assertTrue(File(config, files.first()).exists())
        assertEquals(emptyList(), calls())
    }

    @Test
    fun aSessionThatStartedToRunAfterTheQuestionIsNotStopped() = runTest {
        list(jobRow(JOB, SESSION))
        val confirmed = planned()
        list(jobRow(JOB, SESSION, pid = 7))

        assertEquals(failure(ChangeError.Busy), delete(confirmed))
        assertEquals(emptyList(), calls())
        assertTrue(File(config, files.first()).exists())
    }

    @Test
    fun aSessionThatRanAtTheQuestionIsStoppedAndDeleted() = runTest {
        list(jobRow(JOB, SESSION, pid = 7))
        val confirmed = planned()

        assertEquals(setOf(JOB), confirmed.running)
        assertEquals(Outcome.Success(Unit), delete(confirmed))
        assertEquals(listOf("stop $JOB"), calls())
        assertTrue(files.none { File(config, it).exists() })
    }

    @Test
    fun nothingIsStoppedWhenTheSessionCannotBeWrittenDown() = runTest {
        list(jobRow(JOB, SESSION, pid = 7))
        val confirmed = planned()

        val homeless = CliSessionChanger.change(link, row.copy(cwd = null), SessionChange.Delete(confirmed, TITLE))
        val long = delete(confirmed, title = "x".repeat(200_000))

        assertTrue(homeless is Outcome.Failure)
        assertTrue(long is Outcome.Failure)
        assertEquals(emptyList(), calls())
        assertTrue(File(config, files.first()).exists())
    }

    @Test
    fun aRollbackNeverWritesOverWhatIsNewAndSaysSo() = runTest {
        val confirmed = planned()
        program("mv", STUCK_MOVE)

        val error = (delete(confirmed) as Outcome.Failure).error as ChangeError.NotMoved

        assertEquals(false, error.putBack)
        assertEquals("newer\n", File(config, files.first()).readText())
        val entry = entries().single()
        assertEquals(entry.folder, error.folder)
        assertEquals(null, entry.manifest)
        assertEquals("content of ${files.first()}", File(config, "trash/${entry.folder}/${files.first()}").readText())
    }

    @Test
    fun aFolderThatAnInterruptedDeleteLeftIsListedAsDamaged() = runTest {
        write("trash/familiar-20261225T010101Z/projects/-w-app/$SESSION.jsonl", "half")
        write("trash/familiar-20261225T000000Z/restored.json", "{}")

        assertEquals(listOf(TrashEntry("familiar-20261225T010101Z", null)), entries())
    }

    @Test
    fun thePlanNamesOnlyWhatThereIsOfTheSession() = runTest {
        val plan = planned()
        assertEquals(config.canonicalPath, plan.root)
        assertEquals(
            listOf(
                TrashKind.Transcript to "projects/-w-app/$SESSION.jsonl",
                TrashKind.SessionFolder to "projects/-w-app/$SESSION",
                TrashKind.Job to "jobs/$JOB",
                TrashKind.SessionEnvironment to "session-env/$SESSION",
                TrashKind.FileHistory to "file-history/$SESSION",
                TrashKind.Tasks to "tasks/$SESSION",
            ),
            plan.items.map { it.item.kind to it.item.path },
        )
        assertEquals(1L, plan.items[1].files)
        assertEquals("content of ${files[1]}".length.toLong(), plan.items[1].bytes)
    }

    @Test
    fun aDeletedSessionComesBackByteForByte() = runTest {
        val before = contents()
        list(jobRow(JOB, SESSION))

        assertEquals(Outcome.Success(Unit), delete(planned()))
        assertTrue(files.none { File(config, it).exists() })
        // The command's own removal would erase the scratch files for good; the move alone takes the job off the list.
        assertEquals(emptyList(), calls())
        assertEquals(emptyList(), listed())
        val entry = entries().single()
        val manifest = assertNotNull(entry.manifest)
        assertEquals(SESSION, manifest.sessionId)
        assertEquals(folder.path, manifest.cwd)
        assertTrue(manifest.title.startsWith("Fix \"the\" parser"))
        assertEquals(6, manifest.items.size)

        assertEquals(Outcome.Success(Unit), CliSessionTrash.restore(link, entry))
        assertEquals(before, contents())
        assertEquals(listOf<String?>(JOB), listed())
        assertEquals(emptyList(), entries())
        assertTrue(File(config, "trash/${entry.folder}/restored.json").exists())
    }

    @Test
    fun nothingIsOverwrittenByARestore() = runTest {
        delete(planned())
        val entry = entries().single()
        write("projects/-elsewhere/$SESSION.jsonl", "new")
        assertEquals(failure(ChangeError.InTheWay), CliSessionTrash.restore(link, entry))
        File(config, "projects/-elsewhere/$SESSION.jsonl").delete()

        write("tasks/$SESSION/1.json", "new")
        assertEquals(failure(ChangeError.InTheWay), CliSessionTrash.restore(link, entry))
        assertFalse(File(config, "projects/-w-app/$SESSION.jsonl").exists())
    }

    @Test
    fun aRestoreWithAMissingFileMovesNothing() = runTest {
        delete(planned())
        val entry = entries().single()
        File(config, "trash/${entry.folder}/tasks/$SESSION").deleteRecursively()

        assertEquals(failure(ChangeError.TrashDamaged), CliSessionTrash.restore(link, entry))
        assertTrue(File(config, "trash/${entry.folder}/projects/-w-app/$SESSION.jsonl").exists())
    }

    @Test
    fun moreThanThePersonSawMovesNothing() = runTest {
        val confirmed = planned().let { it.copy(items = it.items.drop(1)) }
        assertEquals(failure(ChangeError.PlanGrew), delete(confirmed))
        assertTrue(File(config, files.first()).exists())
        assertFalse(File(config, "trash").exists())
    }

    @Test
    fun aSessionThatATerminalRunsIsNotDeleted() = runTest {
        val confirmed = planned()
        list("""{"sessionId":"$SESSION","kind":"interactive","pid":7,"cwd":"/w"}""")
        assertEquals(failure(ChangeError.HeldElsewhere), delete(confirmed))
        assertTrue(File(config, files.first()).exists())
    }

    @Test
    fun aFolderThatLeadsOutsideIsNeverTouched() = runTest {
        val outside = File(home, "outside").apply { mkdirs() }
        File(outside, "$SESSION.jsonl").writeText("mine")
        Files.createSymbolicLink(File(config, "projects/-link").toPath(), outside.toPath())

        assertEquals(failure(ChangeError.Outside), CliSessionTrash.plan(link, row))
        assertEquals("mine", File(outside, "$SESSION.jsonl").readText())
    }

    @Test
    fun aSessionWithoutFilesHasNothingToDelete() = runTest {
        val none = row.copy(sessionId = "0a1b2c3d-0000-4000-8000-000000000009")
        assertEquals(failure(ChangeError.NothingToDelete), CliSessionTrash.plan(link, none))
    }

    @Test
    fun aManifestThatNamesAnythingElseIsNotRead() = runTest {
        val good = """"kind":"tasks","rel":"tasks/$SESSION""""
        fun manifest(items: String, id: String = SESSION) =
            """{"version":1,"tool":"familiar","createdAt":"2026-12-25T01:02:03.456Z","sessionId":"$id",""" +
                """"cwd":"/w","title":"t","items":[$items]}"""
        assertNotNull(manifestOf(manifest("{$good}")))
        listOf(
            manifest(""),
            manifest("""{"kind":"tasks","rel":"tasks/$OTHER"}"""),
            manifest("""{"kind":"tasks","rel":"../$SESSION"}"""),
            manifest("""{"kind":"transcript","rel":"projects/../$SESSION.jsonl"}"""),
            manifest("""{"kind":"job","rel":"jobs/.."}"""),
            manifest("""{"kind":"shell","rel":"tasks/$SESSION"}"""),
            manifest("{$good},{$good}"),
            manifest("{$good}", id = "x"),
            manifest("{$good}").replace("familiar", "other"),
            manifest("{$good}").replace("\"/w\"", "\"w\""),
            "not json",
            "",
        ).forEach { assertNull(manifestOf(it), it) }
    }

    @Test
    fun anUnreadableManifestIsListedAndCannotBeRestored() = runTest {
        write("trash/familiar-20261225T000000Z/manifest.json", "{broken")
        write("trash/familiar-20261224T000000Z-1/restored.json", "{}")
        write("trash/not-ours/manifest.json", "{}")

        val entry = entries().single()
        assertEquals(TrashEntry("familiar-20261225T000000Z", null), entry)
        assertEquals(failure(ChangeError.TrashDamaged), CliSessionTrash.restore(link, entry))
    }
}
