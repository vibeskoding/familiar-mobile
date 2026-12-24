package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.terminal.OpenError
import com.vibeskoding.familiar.host.terminal.TerminalChannel
import com.vibeskoding.familiar.host.terminal.TerminalPlace
import com.vibeskoding.familiar.host.terminal.TerminalSize
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private const val COMPUTER = 1L
private val VIEW = TerminalSize(columns = 40, rows = 20)
private val RUNNING = SessionRow(id = "99ee0aa8", kind = SessionRow.KIND_BACKGROUND, pid = 4242L)

class CliTerminalsTest {
    private val ref = SessionRef(COMPUTER, requireNotNull(SessionId.parse("s1").getOrNull()))
    private val session = TerminalPlace.Session(ref)
    private val opened = mutableListOf<Pair<String, TerminalSize>>()
    private val answers = mutableMapOf<String, String>()
    private val computer = OneComputer(
        ScriptedLink(answers::get) { command, size ->
            opened += command to size
            SilentChannel
        },
    )

    private fun terminals(row: SessionRow? = null) = CliTerminals(computer, OneSession { row })

    @Test
    fun aRunningSessionIsAttachedWithTheSizeOfTheView() = runTest {
        assertNotNull(terminals(RUNNING).open(session, VIEW).getOrNull())
        val (command, size) = opened.single()
        assertEquals("""TERM=xterm-256color exec "${'$'}cli" attach 99ee0aa8""", command.trim().lines().last())
        assertEquals(VIEW, size)
    }

    @Test
    fun theAgentViewNeedsNoSession() = runTest {
        assertNotNull(terminals().open(TerminalPlace.AgentView(COMPUTER), VIEW).getOrNull())
        val last = opened.single().first.trim().lines().last()
        assertEquals("""TERM=xterm-256color exec "${'$'}cli" agents""", last)
    }

    @Test
    fun aSessionThatWaitsForAnAnswerIsAttached() = runTest {
        // Unlike the driver: the terminal is where the person answers what the chat cannot show.
        assertNotNull(terminals(RUNNING.copy(waitingFor = "trust")).open(session, VIEW).getOrNull())
    }

    @Test
    fun aSessionOfAnotherWindowIsLeftAlone() = runTest {
        listOf(RUNNING.copy(inPanel = true), RUNNING.copy(inOtherWindow = true)).forEach { row ->
            assertEquals(OpenError.HeldElsewhere, terminals(row).open(session, VIEW).errorOrNull())
        }
        assertEquals(emptyList(), opened)
    }

    @Test
    fun onlyARunningJobWithASafeIdIsAttached() = runTest {
        val rows = listOf(
            RUNNING.copy(pid = null),
            RUNNING.copy(id = null),
            RUNNING.copy(id = "x; reboot"),
            RUNNING.copy(kind = "interactive"),
        )
        rows.forEach { assertEquals(OpenError.NotRunning, terminals(it).open(session, VIEW).errorOrNull()) }
        assertEquals(OpenError.NotRunning, terminals().open(session, VIEW).errorOrNull())
        assertEquals(emptyList(), opened)
    }

    @Test
    fun withoutAConnectionThereIsNoTerminal() = runTest {
        computer.link = null
        val error = terminals(RUNNING).open(session, VIEW).errorOrNull()
        assertEquals(OpenError.Host(HostError.NotConnected), error)
    }

    @Test
    fun theEndIsTheProgramsOnlyWhileItsOwnLinkAnswers() = runTest {
        val terminal = assertNotNull(terminals(RUNNING).open(session, VIEW).getOrNull())
        assertFalse(terminal.hasEnded())
        computer.link = ScriptedLink({ "" }) { _, _ -> SilentChannel }
        assertFalse(terminal.hasEnded(), "a new link says nothing about the old one")
        answers[AttachScripts.NOTHING] = ""
        assertTrue(terminal.hasEnded())
    }

    @Test
    fun aSessionIsOverWhenItIsNoLongerListedWithAProcess() = runTest {
        var row: SessionRow? = RUNNING
        val terminal = assertNotNull(
            CliTerminals(computer, OneSession { row }).open(session, VIEW).getOrNull(),
        )
        assertFalse(terminal.isSessionOver(), "it was only left")
        row = null
        assertTrue(terminal.isSessionOver(), "it left the list")
        row = RUNNING.copy(pid = null)
        assertTrue(terminal.isSessionOver())
        val agents = terminals(row).open(TerminalPlace.AgentView(COMPUTER), VIEW).getOrNull()
        assertFalse(assertNotNull(agents).isSessionOver())
    }

    private object SilentChannel : TerminalChannel {
        override val output: Flow<ByteArray> = emptyFlow()

        override suspend fun write(bytes: ByteArray): Outcome<Unit, HostError> = Outcome.Success(Unit)

        override suspend fun resize(size: TerminalSize): Outcome<Unit, HostError> = Outcome.Success(Unit)

        override suspend fun close() = Unit
    }
}
