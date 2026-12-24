package com.vibeskoding.familiar.app.presentation.chat

import com.vibeskoding.familiar.adapter.cli.CliConversationReader
import com.vibeskoding.familiar.app.data.chat.LiveConversations
import com.vibeskoding.familiar.app.support.TestComputer
import com.vibeskoding.familiar.app.support.TestComputer.Companion.prompt
import com.vibeskoding.familiar.core.render.plainText
import com.vibeskoding.familiar.core.session.TurnState
import com.vibeskoding.familiar.core.transcript.AgentFacts
import com.vibeskoding.familiar.core.transcript.AgentId
import com.vibeskoding.familiar.core.transcript.AgentRun
import com.vibeskoding.familiar.core.transcript.AgentState
import com.vibeskoding.familiar.core.transcript.AgentTally
import com.vibeskoding.familiar.core.transcript.ToolKind
import com.vibeskoding.familiar.host.transcript.AgentsNow
import com.vibeskoding.familiar.ui.system.render.NativeMarkdown
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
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
import kotlin.time.Duration.Companion.minutes

private const val PROMPTS = 40
private const val PROMPT_CHARS = 20_000

/** The holder with the real reader of transcript files over a computer in memory. */
@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val scope = CoroutineScope(dispatcher + SupervisorJob())
    private val computer = TestComputer()
    private val turn = MutableSharedFlow<TurnState>(replay = 1)
    private val agents = MutableStateFlow<AgentsNow>(AgentsNow.Loading)
    private var retries = 0

    @BeforeEach
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterEach
    fun tearDown() {
        scope.cancel()
        Dispatchers.resetMain()
    }

    /** A holder whose screen is shown. */
    private fun open(): ChatViewModel {
        val reader = CliConversationReader(computer.connections)
        val live = LiveConversations({ reader }, scope, dispatcher).of(computer.session)
        val holder = ChatViewModel(
            live = live,
            turn = turn,
            agents = agents,
            earlier = { reader.earlier(computer.session, it) },
            reconnect = { retries++ },
            markdown = NativeMarkdown,
            work = dispatcher,
        )
        scope.launch { holder.state.collect { } }
        return holder
    }

    private fun textOf(row: ChatRow) = (row as? ChatRow.Message)?.text ?: plainText(assertIs<ChatRow.Reply>(row).block)

    private fun content(holder: ChatViewModel) = assertIs<ChatState.Content>(holder.state.value)

    @Test
    fun aConversationIsReadFromTheComputer() {
        computer.connect()
        computer.write(prompt("hello"), """{"type":"assistant","message":{"content":[{"type":"text","text":"hi"}]}}""")
        val state = content(open())
        assertEquals(listOf("hello", "hi"), state.rows.map(::textOf))
        assertEquals(Older.None, state.older)
    }

    @Test
    fun aCallFollowsTheTurnUntilItsResultComes() {
        computer.connect()
        val call = """{"type":"tool_use","id":"t","name":"Bash","input":{}}"""
        computer.write("""{"type":"assistant","message":{"content":[$call]}}""")
        val holder = open()
        fun outcome() = assertIs<ChatRow.Step>(content(holder).rows.single()).outcome
        assertEquals(StepOutcome.NoResult, outcome())
        turn.tryEmit(TurnState.Working)
        assertEquals(StepOutcome.Running, outcome())
        assertEquals(Working(null, 0L, ToolKind.Run, agents = 0), content(holder).working)
        turn.tryEmit(TurnState.WaitingForPerson)
        assertEquals(null, content(holder).working)
        assertEquals(StepOutcome.WaitingForPermission, outcome())
    }

    @Test
    fun anAgentBesideTheConversationIsFollowedByItsOwnState() {
        computer.connect()
        val call = """{"type":"tool_use","id":"t","name":"Agent","input":{"subagent_type":"Explore"}}"""
        val block = """{"type":"tool_result","tool_use_id":"t","content":"Started"}"""
        computer.write(
            """{"type":"assistant","message":{"content":[$call]}}""",
            """{"type":"user","message":{"content":[$block]},"toolUseResult":{"isAsync":true}}""",
        )
        val holder = open()
        fun step() = assertIs<ChatRow.Step>(content(holder).rows.single())
        assertEquals(StepOutcome.NoResult to null, step().outcome to step().agentId)
        val id = checkNotNull(AgentId.parse("a1"))
        val run = AgentRun(AgentFacts(id, callId = "t"), AgentState.Running, 0, 3L, 5L, millis = null)
        turn.tryEmit(TurnState.Working)
        agents.value = AgentsNow.Known(listOf(run), aheadMillis = 0L)
        assertEquals(StepOutcome.Running to id, step().outcome to step().agentId)
        assertEquals(null, step().agent)
        assertEquals(1, content(holder).working?.agents)
        agents.value = AgentsNow.Known(listOf(run.copy(state = AgentState.Done, millis = 7L)), aheadMillis = 0L)
        assertEquals(StepOutcome.Done to AgentTally(3L, 5L, 7L), step().outcome to step().agent)
        assertEquals(0, content(holder).working?.agents)
    }

    @Test
    fun aConversationWithoutAMessageIsEmpty() {
        computer.connect()
        computer.write()
        assertEquals(ChatState.Empty, open().state.value)
        computer.write("""{"type":"mode"}""")
        assertEquals(ChatState.Empty, open().state.value)
    }

    @Test
    fun aFailureIsNamedAndTheConversationOpensWhenTheComputerIsBack() {
        val holder = open()
        assertEquals(ChatState.Failed(ChatProblem.NotConnected), holder.state.value)
        holder.retry()
        assertEquals(1, retries)
        computer.connect()
        dispatcher.scheduler.advanceTimeBy(1.minutes)
        assertEquals(ChatState.Failed(ChatProblem.NotFound), holder.state.value)
        computer.write(prompt("hello"))
        assertEquals(1, content(holder).rows.size)
    }

    @Test
    fun olderPagesArePutBeforeTheRowsUntilTheStart() {
        computer.connect()
        val texts = List(PROMPTS) { "$it".padEnd(PROMPT_CHARS, 'x') }
        computer.write(*texts.map(::prompt).toTypedArray())
        val holder = open()
        val first = content(holder).rows
        assertEquals(Older.More, content(holder).older)
        while (content(holder).older == Older.More) holder.loadOlder()
        val all = content(holder).rows
        assertEquals(first, all.takeLast(first.size))
        assertEquals(texts.joinToString(""), all.joinToString("") { (it as ChatRow.Message).text })
        assertEquals(all.size, all.map { it.key }.toSet().size)
        holder.loadOlder()
        assertEquals(all, content(holder).rows)
    }

    @Test
    fun aFailedOlderPageKeepsTheRowsAndCanBeReadAgain() {
        computer.connect()
        computer.write(*Array(PROMPTS) { prompt("x".repeat(PROMPT_CHARS)) })
        val holder = open()
        val rows = content(holder).rows
        computer.connections.links.clear()
        holder.loadOlder()
        assertEquals(ChatState.Content(rows, Older.Failed), holder.state.value)
        computer.connect()
        holder.loadOlder()
        assertEquals(true, content(holder).rows.size > rows.size)
    }

    @Test
    fun aResultOnANewerPageBelongsToItsOlderCall() {
        computer.connect()
        val call = """{"type":"assistant","message":{"content":[{"type":"tool_use","id":"t","name":"Bash"}]}}"""
        val result = """{"type":"user","message":{"content":[{"type":"tool_result","tool_use_id":"t"}]}}"""
        computer.write(call, *Array(PROMPTS) { prompt("x".repeat(PROMPT_CHARS)) }, result)
        val holder = open()
        while (content(holder).older == Older.More) holder.loadOlder()
        assertEquals(StepOutcome.Done, assertIs<ChatRow.Step>(content(holder).rows.first()).outcome)
    }

    @Test
    fun newMessagesJoinThePagesThatWereLoaded() {
        computer.connect()
        computer.write(*Array(PROMPTS) { prompt("$it".padEnd(PROMPT_CHARS, 'x')) })
        val holder = open()
        while (content(holder).older == Older.More) holder.loadOlder()
        val before = content(holder).rows
        computer.append(prompt("new"))
        val after = content(holder).rows
        assertEquals(before, after.dropLast(1))
        assertEquals("new", assertIs<ChatRow.Message>(after.last()).text)
    }

    @Test
    fun aReplacedConversationForgetsThePagesOfTheOldOne() {
        computer.connect()
        computer.write(*Array(PROMPTS) { prompt("$it".padEnd(PROMPT_CHARS, 'x')) })
        val holder = open()
        holder.loadOlder()
        computer.write(prompt("other"))
        assertEquals("other", assertIs<ChatRow.Message>(content(holder).rows.single()).text)
        assertEquals(Older.None, content(holder).older)
    }

    @Test
    fun aLostConnectionKeepsTheRowsAndIsNamed() {
        computer.connect()
        computer.write(prompt("a"))
        val holder = open()
        val rows = content(holder).rows
        computer.disconnect()
        assertEquals(ChatState.Content(rows, Older.None, ChatProblem.NotConnected), holder.state.value)
    }

    private fun linked(id: String, parent: String?, text: String) =
        """{"type":"user","uuid":"$id","parentUuid":${parent?.let { "\"$it\"" }},"message":{"content":"$text"}}"""

    @Test
    fun whatARewindLeftBehindIsFoldedAndCanBeRead() {
        computer.connect()
        computer.write(linked("a", null, "first"), linked("b", "a", "second"), linked("c", "b", "third"))
        val holder = open()
        assertEquals(3, content(holder).rows.size)
        computer.append(linked("d", "a", "other"))
        val (first, mark, other) = content(holder).rows
        assertEquals(listOf("first", "other"), listOf(first, other).map(::textOf))
        assertEquals(2, assertIs<ChatRow.Rewound>(mark).messages)
        holder.toggle(mark.key)
        val rows = content(holder).rows
        assertEquals(listOf("second", "third"), rows.subList(2, 4).map(::textOf))
        assertEquals(PointKind.RewoundEnd, assertIs<ChatRow.Point>(rows[4]).kind)
        assertEquals(rows.size, rows.map { it.key }.toSet().size)
    }

    @Test
    fun aRewindAcrossPagesIsMarkedOnceItsParentIsRead() {
        computer.connect()
        val long = List(PROMPTS) { linked("m$it", if (it == 0) null else "m${it - 1}", "x".repeat(PROMPT_CHARS)) }
        computer.write(*long.toTypedArray(), linked("z", "m0", "other"))
        val holder = open()
        assertEquals(emptyList(), content(holder).rows.filterIsInstance<ChatRow.Rewound>())
        while (content(holder).older == Older.More) holder.loadOlder()
        assertEquals(PROMPTS - 1, content(holder).rows.filterIsInstance<ChatRow.Rewound>().single().messages)
    }

    @Test
    fun aStepOpensAndCloses() {
        computer.connect()
        computer.write(prompt("<bash-input>ls</bash-input>"))
        val holder = open()
        val step = assertIs<ChatRow.Step>(content(holder).rows.single())
        holder.toggle(step.key)
        assertEquals("ls", assertIs<ChatRow.Detail>(content(holder).rows.last()).text)
        holder.toggle(step.key)
        assertEquals(listOf<ChatRow>(step), content(holder).rows)
    }
}
