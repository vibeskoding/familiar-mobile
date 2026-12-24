package com.vibeskoding.familiar.app.presentation.projects

import com.vibeskoding.familiar.core.project.ProjectRef
import com.vibeskoding.familiar.core.project.knownProjects
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.fake.FakeConnections
import com.vibeskoding.familiar.host.fake.FakeLink
import com.vibeskoding.familiar.host.fake.FakePromptDesk
import com.vibeskoding.familiar.host.fake.InMemoryPhoneState
import com.vibeskoding.familiar.host.project.ProjectMemory
import com.vibeskoding.familiar.host.session.NewSessionPorts
import com.vibeskoding.familiar.host.session.NewSessionState
import com.vibeskoding.familiar.host.session.NewSessions
import com.vibeskoding.familiar.host.session.SessionStarter
import com.vibeskoding.familiar.host.session.StartError
import com.vibeskoding.familiar.host.session.StartRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class NewSessionModelTest {
    private val main = StandardTestDispatcher()
    private val phone = InMemoryPhoneState()
    private val memory = ProjectMemory(phone) { 1 }
    private val asked = mutableListOf<StartRequest>()
    private val starter = SessionStarter { _, request ->
        asked += request
        Outcome.Failure(StartError.FolderGone)
    }

    @Before
    fun useTestClock() = Dispatchers.setMain(main)

    @After
    fun restoreMain() = Dispatchers.resetMain()

    private fun TestScope.model(): NewSessionModel {
        val rows = mapOf(1L to listOf(SessionRow(cwd = "/w/a", lastActivity = 1), SessionRow(cwd = "/w/b")))
        val known = memory.remembered().map { knownProjects(rows, it) }
        val connections = FakeConnections(mutableMapOf(1L to FakeLink()))
        val ports = NewSessionPorts(connections, starter, onStarted = {}) { FakePromptDesk() }
        val sources = ProjectSources(known, memory.remembered(), flowOf(mapOf(1L to "desk")))
        val model = NewSessionModel(sources, memory, NewSessions(ports, backgroundScope), phone)
        backgroundScope.launch { model.state.collect() }
        runCurrent()
        return model
    }

    @Test
    fun theChosenProjectIsWhereTheSessionStarts() = runTest(main) {
        val model = model()
        assertEquals(ProjectRef(1, "/w/a"), model.state.value.target)
        model.choose(ProjectRef(1, "/w/b"))
        runCurrent()
        assertEquals(ProjectRef(1, "/w/b"), model.state.value.target)
        model.start("  \n", name = "n")
        model.start("go\n", name = "n")
        runCurrent()
        assertEquals(listOf(StartRequest(1, "/w/b", "go\n", "n")), asked)
        assertEquals(StartStage.Failed(StartProblem.FolderGone), model.state.value.start)
    }

    @Test
    fun theProjectStaysWhileThePersonAnswersAboutTrust() = runTest(main) {
        val model = model()
        model.start("go", name = "")
        runCurrent()
        model.leaveForTrust(ProjectRef(1, "/w/b"))
        runCurrent()
        assertEquals(ProjectRef(1, "/w/b") to StartStage.Ready, model.state.value.let { it.target to it.start })
    }

    @Test
    fun everyErrorHasItsOwnProblem() {
        val problems = mapOf(
            StartError.NoPrompt to StartProblem.NoPrompt,
            StartError.NotFound to StartProblem.NotListed,
            StartError.NotTrusted to StartProblem.NotTrusted(ProjectRef(1, "/w")),
            StartError.Refused("no") to StartProblem.Refused("no"),
            StartError.Host(HostError.TimedOut) to StartProblem.ConnectionFailed,
        )
        val request = StartRequest(1, "/w", "p")
        problems.forEach { (error, problem) ->
            assertEquals(StartStage.Failed(problem), stageOf(NewSessionState.Failed(request, error)))
        }
        assertEquals(StartStage.Waiting, stageOf(NewSessionState.Waiting(request)))
        assertEquals(StartStage.Starting, stageOf(NewSessionState.Starting(request)))
    }

    @Test
    fun aRemovedProjectIsOfferedNoMore() = runTest(main) {
        val model = model()
        model.remove(ProjectRef(1, "/w/a"))
        runCurrent()
        assertEquals(listOf("/w/b"), model.state.value.projects.orEmpty().map { it.ref.folder })
    }

    @Test
    fun aHalfWrittenPromptIsKeptUntilItsSessionOpens() = runTest(main) {
        val model = model()
        assertEquals("", model.draft())
        model.keepDraft("half 😀\n")
        assertEquals("half 😀\n", model().draft())
        model.finish()
        assertEquals("", model.draft())
    }
}
