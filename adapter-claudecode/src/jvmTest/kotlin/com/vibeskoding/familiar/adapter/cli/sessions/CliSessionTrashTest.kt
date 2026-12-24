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

/** Quotes, a line break and an emoji, none of which may break the manifest. */
private val TITLE = """
    Fix "the" parser
    FAMILIAR_MANIFEST 😀
""".trimIndent()

/** Answers the list and writes down every other call. */
private val STUB_COMMAND = $$"""
    #!/bin/sh
    if [ "$1" = agents ]; then cat "$HOME/list"; exit; fi
    echo "$1 $2" >> "$HOME/calls"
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
        "session-env/$SESSION/env",
        "file-history/$SESSION/one@v1",
        "tasks/$SESSION/1.json",
    )
    private val kept = listOf("projects/-w-app/$OTHER.jsonl", "history.jsonl", "jobs/ffeeddcc/state.json")

    init {
        File(home, "list").writeText("[]")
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

    private fun contents(): Map<String, String?> =
        (files + kept).associateWith { path -> File(config, path).takeIf { it.exists() }?.readText() }

    private suspend fun planned(): DeletePlan = checkNotNull(CliSessionTrash.plan(link, row).getOrNull())

    private suspend fun delete(confirmed: DeletePlan, title: String = TITLE) =
        CliSessionChanger.change(link, row, SessionChange.Delete(confirmed, title))

    private suspend fun entries(): List<TrashEntry> = checkNotNull(CliSessionTrash.entries(link).getOrNull())

    private fun failure(error: ChangeError) = Outcome.Failure(error)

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
        val job = """{"id":"$JOB","sessionId":"$SESSION","kind":"background","state":"done","cwd":"${folder.path}"}"""
        File(home, "list").writeText("[$job]")

        assertEquals(Outcome.Success(Unit), delete(planned()))
        assertTrue(files.none { File(config, it).exists() })
        assertEquals(listOf("rm $JOB"), File(home, "calls").readLines())
        val entry = entries().single()
        val manifest = assertNotNull(entry.manifest)
        assertEquals(SESSION, manifest.sessionId)
        assertEquals(folder.path, manifest.cwd)
        assertTrue(manifest.title.startsWith("Fix \"the\" parser"))
        assertEquals(6, manifest.items.size)

        assertEquals(Outcome.Success(Unit), CliSessionTrash.restore(link, entry))
        assertEquals(before, contents())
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
        File(home, "list").writeText("""[{"sessionId":"$SESSION","kind":"interactive","pid":7,"cwd":"/w"}]""")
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
