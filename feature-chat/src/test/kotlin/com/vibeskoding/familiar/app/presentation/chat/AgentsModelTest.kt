package com.vibeskoding.familiar.app.presentation.chat

import com.vibeskoding.familiar.adapter.cli.agents.CliAgentsReader
import com.vibeskoding.familiar.app.data.chat.live
import com.vibeskoding.familiar.app.support.TestComputer
import com.vibeskoding.familiar.core.render.plainText
import com.vibeskoding.familiar.core.transcript.AgentFacts
import com.vibeskoding.familiar.core.transcript.AgentId
import com.vibeskoding.familiar.core.transcript.AgentRun
import com.vibeskoding.familiar.core.transcript.AgentState
import com.vibeskoding.familiar.host.transcript.AgentsNow
import com.vibeskoding.familiar.ui.system.render.NativeMarkdown
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

private const val PATH = "/home/u/projects/p/s1/subagents/agent-a1.jsonl"

/** Fills more than one page of the file, so that the prompt is not on the newest. */
private const val LONG_LINE = 200_000

/** The panel with the real reader of an agent's file over a computer in memory. */
@OptIn(ExperimentalCoroutinesApi::class)
class AgentsModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val scope = CoroutineScope(dispatcher + SupervisorJob())
    private val computer = TestComputer()
    private val id = checkNotNull(AgentId.parse("a1"))
    private val running = AgentRun(AgentFacts(id, task = "Look around"), AgentState.Running, 0, 2L, 5L, millis = null)
    private val agents = MutableStateFlow<AgentsNow>(AgentsNow.Known(listOf(running), aheadMillis = 0L))

    @BeforeEach
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterEach
    fun tearDown() {
        scope.cancel()
        Dispatchers.resetMain()
    }

    private fun open(): AgentsModel {
        val reader = CliAgentsReader(computer.connections)
        var openings = 0L
        val model = AgentsModel(
            agents = agents,
            conversationOf = { agent ->
                val conversation = reader.conversation(agent)
                AgentConversation(
                    live = conversation.live(computer.session, start = null) { ++openings },
                    earlier = { conversation.earlier(computer.session, it) },
                    beginning = { conversation.beginning(computer.session, it) },
                )
            },
            markdown = NativeMarkdown,
            work = dispatcher,
        )
        scope.launch { model.place.collect { } }
        return model
    }

    private fun prompt(text: String) = """{"isSidechain":true,"type":"user","message":{"content":"$text"}}"""

    private fun call(id: String, command: String = "ls") =
        """{"isSidechain":true,"type":"assistant","message":{"content":[{"type":"tool_use","id":"$id",""" +
            """"name":"Bash","input":{"command":"$command"}}]}}"""

    private fun result(id: String) = """{"isSidechain":true,"type":"user","message":{"content":""" +
        """[{"type":"tool_result","tool_use_id":"$id","content":"ok"}]}}"""

    private fun reply(text: String) = """{"isSidechain":true,"type":"assistant","message":""" +
        """{"stop_reason":"end_turn","content":[{"type":"text","text":"$text"}]}}"""

    private fun textOf(row: ChatRow) = plainText(assertIs<ChatRow.Reply>(row).block)

    private fun detail(model: AgentsModel) = assertIs<AgentPlace.One>(model.place.value).detail

    private fun content(model: AgentsModel) = assertIs<AgentWork.Content>(detail(model).work)

    private fun outcomes(rows: List<ChatRow>) = rows.map { assertIs<ChatRow.Step>(it).outcome }

    @Test
    fun anAgentIsFollowedOnlyWhileThePanelShowsIt() {
        computer.connect()
        computer.write(prompt("Find it"), call("c1"), path = PATH)
        val model = open()
        assertEquals(AgentPlace.Closed to 0, model.place.value to computer.following)
        model.openList()
        assertEquals(AgentPlace.List to 0, model.place.value to computer.following)
        model.open(id)
        assertEquals("Look around" to 1, detail(model).agent?.title to computer.following)
        model.openList()
        assertEquals(AgentPlace.List to 0, model.place.value to computer.following)
        model.open(id)
        model.close()
        assertEquals(AgentPlace.Closed to 0, model.place.value to computer.following)
    }

    @Test
    fun itsPromptItsCallsAndThenItsReportShow() {
        computer.connect()
        computer.write(prompt("Find it"), call("c1"), result("c1"), call("c2"), path = PATH)
        val model = open()
        model.open(id)
        val work = content(model)
        assertEquals("Find it", textOf(work.prompt.single()))
        assertEquals(listOf(StepOutcome.Done, StepOutcome.Running), outcomes(work.calls))
        assertEquals(Triple(2, 2L, Older.None), Triple(work.shown, work.total, work.older))
        assertEquals(AgentReport.Pending, work.report)

        model.toggle(work.calls.first().key)
        assertEquals(4, content(model).calls.size)

        agents.value = AgentsNow.Known(listOf(running.copy(state = AgentState.Stopped)), aheadMillis = 0L)
        assertEquals(AgentReport.None, content(model).report)
        computer.write(prompt("Find it"), call("c1"), result("c1"), call("c2"), reply("Found"), path = PATH)
        agents.value = AgentsNow.Known(listOf(running.copy(state = AgentState.Done)), aheadMillis = 0L)
        assertEquals("Found", textOf(assertIs<AgentReport.Written>(content(model).report).rows.single()))
        assertEquals(4, content(model).calls.size)
        val steps = content(model).calls.filterIsInstance<ChatRow.Step>()
        assertEquals(listOf(StepOutcome.Done, StepOutcome.NoResult), outcomes(steps))
    }

    @Test
    fun aLongFileShowsItsPromptAtOnceAndAllItsCallsWhenAsked() {
        computer.connect()
        val calls = Array(25) { call("c$it") }
        val filler = reply("x".repeat(LONG_LINE))
        computer.write(prompt("First"), call("early"), filler, filler, *calls, path = PATH)
        val model = open()
        model.open(id)
        val work = content(model)
        assertEquals("First", textOf(work.prompt.single()))
        assertEquals(Triple(20, 25L, Older.More), Triple(work.shown, work.total, work.older))
        model.showAllCalls()
        val whole = content(model)
        assertEquals(Triple(26, 26L, Older.None), Triple(whole.shown, whole.total, whole.older))
        assertEquals(whole.calls.size, whole.calls.map { it.key }.toSet().size)
    }

    @Test
    fun anAgentWhoseFileCannotBeReadSaysSo() {
        val model = open()
        model.open(id)
        assertEquals(AgentWork.Failed(ChatProblem.NotConnected), detail(model).work)
        agents.value = AgentsNow.Loading
        assertEquals(null, detail(model).agent)
        model.toggle("0/prompt")
        model.close()
        model.showAllCalls()
        assertEquals(AgentPlace.Closed, model.place.value)
    }
}
