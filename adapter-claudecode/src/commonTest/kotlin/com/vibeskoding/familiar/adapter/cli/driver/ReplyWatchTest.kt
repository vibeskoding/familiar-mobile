package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.adapter.cli.LIST_SESSIONS_SCRIPT
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.session.SessionDirectory
import com.vibeskoding.familiar.host.session.WakeError
import com.vibeskoding.familiar.host.terminal.TerminalChannel
import com.vibeskoding.familiar.host.terminal.TerminalSize
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

private const val COMPUTER = 1L
private val SIZE = TerminalSize(columns = 60, rows = 12)

/** A session that waits for its next message, and the same one while its turn runs. */
private val IDLE = SessionRow(
    id = "99ee0aa8",
    sessionId = "s1",
    kind = SessionRow.KIND_BACKGROUND,
    pid = 4242L,
    state = "blocked",
    status = "idle",
)
private val WORKING = IDLE.copy(state = "working", status = "busy")

@OptIn(ExperimentalCoroutinesApi::class)
class ReplyWatchTest {
    private val ref = SessionRef(COMPUTER, requireNotNull(SessionId.parse("s1").getOrNull()))
    private val row = MutableStateFlow<SessionRow?>(IDLE)
    private val attaches = mutableListOf<Screen>()
    private val answers = mutableMapOf<String, String>()
    private val computer = OneComputer(
        ScriptedLink(answers::get) { command, size ->
            Screen(command, size).also { attaches += it }
        },
    )
    private val seen = mutableListOf<List<String>>()

    init {
        answers[AttachScripts.size(requireNotNull(AttachTarget.of(IDLE)))] = "${SIZE.rows} ${SIZE.columns}\n"
    }

    private fun TestScope.watch(locks: SessionLocks = SessionLocks(), isRecorded: Boolean = true) =
        backgroundScope.launch {
            ReplyWatch(computer, Listed(row), locks) { isRecorded }.lines(ref).collect { seen += it }
        }

    private fun TestScope.turnStarts(listed: SessionRow = WORKING) {
        answers[LIST_SESSIONS_SCRIPT] = agentsJson(listOf(listed))
        row.value = listed
        runCurrent()
    }

    private fun TestScope.draws(reply: String) {
        val rule = "─".repeat(SIZE.columns)
        val lines = listOf("● $reply", "", "✻ Thinking…", "", rule, "❯ ", rule)
        attaches.last().bytes.trySend(("\u001B[H\u001B[2J" + lines.joinToString("\r\n")).encodeToByteArray())
        runCurrent()
    }

    @Test
    fun theReplyIsReadWhileTheTurnRunsAndNothingIsEverWritten() = runTest {
        watch()
        runCurrent()
        assertEquals(emptyList(), attaches, "no attach while nothing is written")

        turnStarts()
        val screen = attaches.single()
        assertEquals(SIZE, screen.size, "with the size the session has")
        draws("First words")
        draws("First words and more")
        assertEquals(listOf(emptyList(), listOf("First words"), listOf("First words and more")), seen)

        row.value = IDLE
        runCurrent()
        assertEquals(emptyList(), seen.last(), "the transcript has it now")
        assertEquals(true, screen.isClosed)
        assertEquals(emptyList(), screen.written)
    }

    @Test
    fun theAttachEndsWithTheCollector() = runTest {
        val watching = watch()
        turnStarts()
        watching.cancel()
        runCurrent()
        assertEquals(true, attaches.single().isClosed)
    }

    @Test
    fun aDialogGivesNoLines() = runTest {
        watch()
        turnStarts()
        draws("Words")
        draws("Do you want to proceed?")
        assertEquals(listOf(emptyList(), listOf("Words"), emptyList()), seen)
    }

    @Test
    fun aSessionThatCannotBeReadOrIsHeldElsewhereIsNotAttached() = runTest {
        watch()
        listOf(WORKING.copy(inPanel = true), WORKING.copy(inOtherWindow = true)).forEach {
            turnStarts(it)
            row.value = IDLE
            runCurrent()
        }
        // The list on the computer says that another terminal runs it.
        answers[LIST_SESSIONS_SCRIPT] = agentsJson(listOf(WORKING.copy(kind = "interactive")))
        row.value = WORKING
        runCurrent()
        assertEquals(emptyList(), attaches)
    }

    @Test
    fun aVersionWhoseScreensWereNotRecordedIsNeverRead() = runTest {
        watch(isRecorded = false)
        turnStarts()
        assertEquals(emptyList(), attaches)
        assertEquals(listOf(emptyList<String>()), seen)
    }

    @Test
    fun theAttachWaitsForWhatHoldsTheLockOfTheSession() = runTest {
        val locks = SessionLocks()
        val action = locks.of(ref).apply { lock() }
        watch(locks)
        turnStarts()
        assertEquals(emptyList(), attaches)
        action.unlock()
        runCurrent()
        assertEquals(1, attaches.size)
    }

    private class Listed(private val row: MutableStateFlow<SessionRow?>) : SessionDirectory {
        override fun sessions(): Flow<List<SessionEntry>> = emptyFlow()

        override fun session(ref: SessionRef): Flow<SessionEntry?> =
            row.map { listed -> listed?.let { SessionEntry(ref, "pc", it) } }

        override suspend fun refresh() = Unit

        override suspend fun wake(session: SessionRef): Outcome<SessionRef, WakeError> = error("reading wakes nothing")
    }

    private class Screen(val command: String, val size: TerminalSize) : TerminalChannel {
        val bytes = Channel<ByteArray>(Channel.UNLIMITED)
        val written = mutableListOf<ByteArray>()
        var isClosed = false

        override val output: Flow<ByteArray> = bytes.consumeAsFlow()

        override suspend fun write(bytes: ByteArray): Outcome<Unit, HostError> {
            written += bytes
            return Outcome.Success(Unit)
        }

        override suspend fun resize(size: TerminalSize): Outcome<Unit, HostError> = error("reading never resizes")

        override suspend fun close() {
            isClosed = true
        }
    }
}
