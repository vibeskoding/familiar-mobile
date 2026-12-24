package com.vibeskoding.familiar.app.presentation.chat

import com.vibeskoding.familiar.adapter.cli.CliConversationReader
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.fake.FakeConnections
import com.vibeskoding.familiar.host.fake.FakeLink
import com.vibeskoding.familiar.host.fake.FakeRemoteFiles
import com.vibeskoding.familiar.host.transport.ScriptOutput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration

private const val COMPUTER = 1L
private const val PATH = "/home/u/projects/p/s1.jsonl"
private const val PROMPTS = 40
private const val PROMPT_CHARS = 20_000

/** The holder with the real reader of transcript files over a computer in memory. */
@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val files = FakeRemoteFiles()
    private val connections = FakeConnections()

    /** A computer that finds the conversation at [found]. */
    private class Computer(base: FakeLink, private val found: String) : HostLink by base {
        override suspend fun run(script: String, timeout: Duration): Outcome<ScriptOutput, HostError> =
            Outcome.Success(ScriptOutput(0, found, ""))
    }

    @BeforeEach
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    private fun connect(found: String = "$PATH\n") {
        connections.links[COMPUTER] = Computer(FakeLink(files), found)
    }

    private fun write(vararg lines: String) {
        files.contents[PATH] = lines.joinToString("") { "$it\n" }.encodeToByteArray()
    }

    private fun prompt(text: String) = """{"type":"user","message":{"content":"$text"}}"""

    private fun open(): ChatViewModel {
        val id = checkNotNull(SessionId.parse("s1").getOrNull())
        return ChatViewModel(CliConversationReader(connections), SessionRef(COMPUTER, id), dispatcher)
    }

    private fun content(holder: ChatViewModel) = assertIs<ChatState.Content>(holder.state.value)

    @Test
    fun aConversationIsReadFromTheComputer() {
        connect()
        write(prompt("hello"), """{"type":"assistant","message":{"content":[{"type":"text","text":"hi"}]}}""")
        val state = content(open())
        assertEquals(listOf("hello", "hi"), state.rows.map { (it as ChatRow.Message).text })
        assertEquals(Older.None, state.older)
    }

    @Test
    fun aConversationWithoutAMessageIsEmpty() {
        connect()
        write()
        assertEquals(ChatState.Empty, open().state.value)
        write("""{"type":"mode"}""")
        assertEquals(ChatState.Empty, open().state.value)
    }

    @Test
    fun aFailureIsNamedAndTheNextTryReads() {
        val holder = open()
        assertEquals(ChatState.Failed(ChatProblem.NotConnected), holder.state.value)
        connect(found = "")
        holder.retry()
        assertEquals(ChatState.Failed(ChatProblem.NotFound), holder.state.value)
        connect()
        write(prompt("hello"))
        holder.retry()
        assertEquals(1, content(holder).rows.size)
    }

    @Test
    fun olderPagesArePutBeforeTheRowsUntilTheStart() {
        connect()
        val texts = List(PROMPTS) { "$it".padEnd(PROMPT_CHARS, 'x') }
        write(*texts.map(::prompt).toTypedArray())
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
        connect()
        write(*Array(PROMPTS) { prompt("x".repeat(PROMPT_CHARS)) })
        val holder = open()
        val rows = content(holder).rows
        connections.links.clear()
        holder.loadOlder()
        assertEquals(ChatState.Content(rows, Older.Failed), holder.state.value)
        connect()
        holder.loadOlder()
        assertEquals(true, content(holder).rows.size > rows.size)
    }

    @Test
    fun aResultOnANewerPageBelongsToItsOlderCall() {
        connect()
        val call = """{"type":"assistant","message":{"content":[{"type":"tool_use","id":"t","name":"Bash"}]}}"""
        val result = """{"type":"user","message":{"content":[{"type":"tool_result","tool_use_id":"t"}]}}"""
        write(call, *Array(PROMPTS) { prompt("x".repeat(PROMPT_CHARS)) }, result)
        val holder = open()
        while (content(holder).older == Older.More) holder.loadOlder()
        assertEquals(StepOutcome.Done, assertIs<ChatRow.Step>(content(holder).rows.first()).outcome)
    }

    @Test
    fun aStepOpensAndCloses() {
        connect()
        write(prompt("<bash-input>ls</bash-input>"))
        val holder = open()
        val step = assertIs<ChatRow.Step>(content(holder).rows.single())
        holder.toggle(step.key)
        assertEquals("ls", assertIs<ChatRow.Detail>(content(holder).rows.last()).text)
        holder.toggle(step.key)
        assertEquals(listOf<ChatRow>(step), content(holder).rows)
    }
}
