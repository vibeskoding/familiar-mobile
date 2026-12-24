package com.vibeskoding.familiar.app.presentation.files

import com.vibeskoding.familiar.adapter.cli.files.CliPlaces
import com.vibeskoding.familiar.app.files.LocalHost
import com.vibeskoding.familiar.core.files.FolderProblem
import com.vibeskoding.familiar.core.files.TreeRow
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.host.fake.FakeConnections
import com.vibeskoding.familiar.host.fake.FakeSessionDirectory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.createParentDirectories
import kotlin.io.path.createSymbolicLinkPointingTo
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

private const val COMPUTER = 1L

@OptIn(ExperimentalCoroutinesApi::class)
class ExplorerModelTest {
    @TempDir
    lateinit var folder: Path

    private val dispatcher = StandardTestDispatcher()
    private val session = SessionRef(COMPUTER, assertNotNull(SessionId.parse("12345678").getOrNull()))
    private val activity = MutableSharedFlow<Unit>()
    private val connections = FakeConnections()
    private lateinit var host: LocalHost
    private lateinit var home: Path
    private lateinit var project: Path

    @BeforeTest
    fun prepare() {
        Dispatchers.setMain(dispatcher)
        home = folder.toRealPath()
        project = home.resolve("app").createDirectories()
        put("app/src/main.kt")
        put("app/.env")
        put("other/notes/a.txt")
        project.resolve("out").createSymbolicLinkPointingTo(home.resolve("other"))
        host = LocalHost(mapOf("HOME" to home.toString()))
        connections.links[COMPUTER] = host
    }

    @AfterTest
    fun restore() = Dispatchers.resetMain()

    private fun put(path: String) = home.resolve(path).createParentDirectories().writeText(path)

    private fun TestScope.model(cwd: String? = project.toString()): ExplorerModel {
        val directory = FakeSessionDirectory(listOf(SessionEntry(session, "PC", SessionRow(cwd = cwd))))
        val access = ProjectAccess(connections, directory, CliPlaces())
        return ExplorerModel({ access.open(session) }, activity, dispatcher, Consents()).also { runCurrent() }
    }

    private val ExplorerModel.names
        get() = state.value.rows.map { row ->
            when (row) {
                is TreeRow.Node -> row.node.name
                is TreeRow.Note -> row.note.toString()
            }
        }

    private fun TestScope.choose(model: ExplorerModel, name: String) {
        val row = model.state.value.rows.filterIsInstance<TreeRow.Node>().first { it.node.name == name }
        model.onEvent(ExplorerEvent.Choose(row))
        runCurrent()
    }

    @Test
    fun opensTheProjectAndItsFolders() = runTest(dispatcher) {
        val model = model()
        assertEquals(listOf("src", ".env", "out"), model.names)
        assertEquals(GitLine.Hidden, model.state.value.git)
        choose(model, "src")
        assertEquals(listOf("src", "main.kt", ".env", "out"), model.names)
        choose(model, "main.kt")
        assertEquals("$project/src/main.kt", model.openFiles.first())
        choose(model, "src")
        assertEquals(listOf("src", ".env", "out"), model.names)
    }

    @Test
    fun aSecretOnlyShowsTheNotice() = runTest(dispatcher) {
        val model = model()
        choose(model, ".env")
        assertEquals(ExplorerPrompt.Protected, model.state.value.prompt)
        model.onEvent(ExplorerEvent.Dismiss)
        assertNull(model.state.value.prompt)
    }

    @Test
    fun aLinkOutOfTheProjectAsksOnce() = runTest(dispatcher) {
        val model = model()
        choose(model, "out")
        val question = assertIs<ExplorerPrompt.LeavesProject>(model.state.value.prompt)
        assertEquals("$home/other", question.target)
        assertEquals(listOf("src", ".env", "out"), model.names)
        model.onEvent(ExplorerEvent.Follow(question))
        runCurrent()
        assertEquals(listOf("src", ".env", "out", "notes"), model.names)
        choose(model, "notes")
        choose(model, "a.txt")
        assertNull(model.state.value.prompt)
        assertEquals("$home/other/notes/a.txt", model.openFiles.first())
    }

    @Test
    fun aChangeShowsByItself() = runTest(dispatcher) {
        val model = model()
        val view = launch { model.keepFresh() }
        runCurrent()
        put("app/by-agent.txt")
        activity.emit(Unit)
        advanceTimeBy(501)
        runCurrent()
        assertEquals(listOf("src", ".env", "by-agent.txt", "out"), model.names)
        put("app/by-person.txt")
        advanceTimeBy(10_000)
        runCurrent()
        assertEquals(listOf("src", ".env", "by-agent.txt", "by-person.txt", "out"), model.names)
        view.cancel()
    }

    @Test
    fun whatWasReadStaysWhenTheConnectionIsGone() = runTest(dispatcher) {
        val model = model()
        host.online = false
        connections.links.clear()
        model.onEvent(ExplorerEvent.Refresh)
        runCurrent()
        assertEquals(FolderProblem.NotConnected, model.state.value.problem)
        assertEquals(3, model.names.size)
        assertNull(model().state.value.tree)
        host.online = true
        connections.links[COMPUTER] = host
        put("app/later.txt")
        model.onEvent(ExplorerEvent.Refresh)
        runCurrent()
        assertNull(model.state.value.problem)
        assertEquals(4, model.names.size)
    }

    @Test
    fun aSessionWithoutAFolderHasNoProject() = runTest(dispatcher) {
        assertEquals(FolderProblem.NotFound, model(cwd = null).state.value.problem)
        assertEquals(FolderProblem.NotFound, model(cwd = "$home/gone").state.value.problem)
    }

    @Test
    fun aRepositoryShowsItsBranch() = runTest(dispatcher) {
        ProcessBuilder("git", "init", "-q", "-b", "main", project.toString()).start().waitFor()
        val model = model()
        val line = assertIs<GitLine.Branch>(model.state.value.git)
        assertEquals("main", line.branch.name)
        assertEquals(3, line.changes)
        model.onEvent(ExplorerEvent.ShowBranch(line))
        runCurrent()
        assertNull(assertIs<ExplorerPrompt.Branch>(model.state.value.prompt).commit)
    }
}
