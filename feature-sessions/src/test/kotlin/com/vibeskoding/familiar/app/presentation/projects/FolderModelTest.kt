package com.vibeskoding.familiar.app.presentation.projects

import com.vibeskoding.familiar.core.project.KnownProject
import com.vibeskoding.familiar.core.project.ProjectRef
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.fake.FakeLink
import com.vibeskoding.familiar.host.fake.FakeRemoteFiles
import com.vibeskoding.familiar.host.files.FileError
import com.vibeskoding.familiar.host.files.RemoteEntry
import com.vibeskoding.familiar.host.files.RemoteFiles
import com.vibeskoding.familiar.host.files.RemoteKind
import com.vibeskoding.familiar.host.transport.ScriptOutput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration

/** The folders of a computer: `/home/me` with a locked folder, a link and a file. */
private class Tree : RemoteFiles by FakeRemoteFiles() {
    val folders = mapOf(
        "/" to listOf("home" to RemoteKind.Folder),
        "/home" to listOf("me" to RemoteKind.Folder),
        "/home/me" to listOf(
            "zeta" to RemoteKind.Folder,
            "Café" to RemoteKind.Folder,
            "notes.txt" to RemoteKind.File,
            ".config" to RemoteKind.Folder,
            "locked" to RemoteKind.Folder,
            "link" to RemoteKind.Link,
        ),
        "/home/me/Café" to emptyList(),
        "/home/me/zeta" to listOf("inner" to RemoteKind.Folder),
    )

    private fun entry(path: String, kind: RemoteKind) = RemoteEntry(path, path.substringAfterLast('/'), kind, 0, 0)

    override suspend fun resolve(path: String): Outcome<String, FileError> =
        Outcome.Success(if (path == ".") "/home/me" else path.replace("/zeta/..", ""))

    override suspend fun stat(path: String): Outcome<RemoteEntry, FileError> = when (path.replace("/zeta/..", "")) {
        in folders -> Outcome.Success(entry(path, RemoteKind.Folder))
        "/home/me/notes.txt" -> Outcome.Success(entry(path, RemoteKind.File))
        "/home/me/locked" -> Outcome.Failure(FileError.NotAllowed)
        else -> Outcome.Failure(FileError.NotFound)
    }

    override fun list(path: String): Flow<Outcome<List<RemoteEntry>, FileError>> = flowOf(
        Outcome.Success(folders.getValue(path).map { (name, kind) -> entry("${path.trimEnd('/')}/$name", kind) }),
    )
}

@OptIn(ExperimentalCoroutinesApi::class)
class FolderModelTest {
    private val main = StandardTestDispatcher()
    private val project = ProjectRef(1, "/w/familiar-mobile")
    private val known = KnownProject(project, sessions = null, pickedAt = 1, isCurrent = false)

    /** Answers the check of folders: what is called locked is locked. */
    private val link = object : HostLink by FakeLink(Tree()) {
        override suspend fun run(script: String, timeout: Duration): Outcome<ScriptOutput, HostError> {
            val paths = script.substringAfterLast("check ").trim().split("' '")
            return Outcome.Success(ScriptOutput(0, paths.joinToString("\n") { if ("locked" in it) "l" else "u" }, ""))
        }
    }

    @Before
    fun useTestClock() = Dispatchers.setMain(main)

    @After
    fun restoreMain() = Dispatchers.resetMain()

    private fun test(startAt: String? = null, body: TestScope.(FolderModel) -> Unit) = runTest(main) {
        val model = FolderModel(FolderReader { Outcome.Success(link) }, flowOf(listOf(known)), startAt, main)
        backgroundScope.launch { model.state.collect() }
        advanceUntilIdle()
        body(model)
    }

    private fun FolderModel.names() = state.value.rows.orEmpty().map { it.name }

    private fun TestScope.type(model: FolderModel, text: String) {
        model.type(text)
        advanceUntilIdle()
    }

    private fun TestScope.submit(model: FolderModel, text: String): Boolean {
        var opened = false
        type(model, text)
        model.submit(text) { opened = true }
        advanceUntilIdle()
        return opened
    }

    @Test
    fun itStartsAtHomeWithFoldersFirst() = test { model ->
        assertEquals("/home/me", model.state.value.folder)
        assertEquals(listOf("/", "/home", "/home/me"), model.state.value.steps.map { it.path })
        assertEquals(listOf("Café", "link", "locked", "zeta", "notes.txt"), model.names())
        val kinds = model.state.value.rows.orEmpty().associate { it.name to it.kind }
        assertEquals(FolderRowKind.Locked, kinds["locked"])
        assertEquals(FolderRowKind.LinkedFolder, kinds["link"])
        assertEquals(FolderRowKind.File, kinds["notes.txt"])
        model.toggleHidden()
        advanceUntilIdle()
        assertTrue(".config" in model.names())
    }

    @Test
    fun aStartFolderThatIsGoneLeavesTheProblemOnTheScreen() = test(startAt = "/gone") { model ->
        assertNull(model.state.value.folder)
        assertEquals(FolderProblem.NotFound, model.state.value.problem)
    }

    @Test
    fun aWordFiltersAndFindsProjects() = test { model ->
        type(model, "cafe")
        assertEquals(listOf("Café"), model.names())
        assertEquals(emptyList(), model.state.value.projects)
        type(model, "fmob")
        assertEquals(emptyList(), model.names())
        assertEquals(listOf(known), model.state.value.projects)
        type(model, ".conf")
        assertEquals(listOf(".config"), model.names())
        type(model, "")
        assertEquals(5, model.names().size)
    }

    @Test
    fun aHalfTypedPathShowsWhatCompletesIt() = test { model ->
        type(model, "zeta/in")
        assertEquals("/home/me/zeta", model.state.value.folder)
        assertEquals(listOf("inner"), model.names())
        type(model, "zeta/")
        assertEquals(listOf("inner"), model.names())
        type(model, "~/caf")
        assertEquals(listOf("Café"), model.names())
        type(model, "nowhere/x")
        assertEquals("/home/me", model.state.value.folder)
    }

    @Test
    fun enterOpensAPathOrTheFirstMatch() = test { model ->
        assertTrue(submit(model, "caf"))
        assertEquals("/home/me/Café", model.state.value.folder)
        assertEquals(emptyList(), model.names())
        assertTrue(submit(model, "/home"))
        assertEquals("/home", model.state.value.folder)
        assertTrue(submit(model, "~/zeta/.."))
        assertEquals("/home/me", model.state.value.folder)
    }

    @Test
    fun aWrongPathSaysWhyAndKeepsTheFolder() = test { model ->
        val problems = mapOf(
            "/home/me/notes.txt" to FolderProblem.NotAFolder,
            "~/nothing" to FolderProblem.NotFound,
            "nothing" to FolderProblem.NotFound,
            "~/locked" to FolderProblem.NotAllowed,
        )
        problems.forEach { (text, problem) ->
            assertEquals(false, submit(model, text), text)
            assertEquals(problem, model.state.value.problem, text)
            assertEquals("/home/me", model.state.value.folder, text)
        }
        model.open("/home")
        advanceUntilIdle()
        assertNull(model.state.value.problem)
    }

    @Test
    fun aLostConnectionIsSaid() = runTest(main) {
        val reader = FolderReader { Outcome.Failure(HostError.NotConnected) }
        val model = FolderModel(reader, flowOf(emptyList()), startAt = null, compute = main)
        backgroundScope.launch { model.state.collect() }
        advanceUntilIdle()
        assertEquals(FolderProblem.NoConnection, model.state.value.problem)
    }
}
