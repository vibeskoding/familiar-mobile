package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.adapter.cli.LIST_SESSIONS_SCRIPT
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.terminal.ScreenEmulator
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.terminal.OpenError
import com.vibeskoding.familiar.host.terminal.TerminalChannel
import com.vibeskoding.familiar.host.terminal.TerminalPlace
import com.vibeskoding.familiar.host.terminal.TerminalSize
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private const val COMPUTER = 1L
private val VIEW = TerminalSize(columns = 40, rows = 20)
private val RUNNING = SessionRow(id = "99ee0aa8", sessionId = "s1", kind = SessionRow.KIND_BACKGROUND, pid = 4242L)

@OptIn(ExperimentalCoroutinesApi::class)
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

    /** The computer lists [listed] now; the app's own list still holds [row]. */
    private fun terminals(row: SessionRow? = null, listed: List<SessionRow> = listOfNotNull(row)): CliTerminals {
        answers[LIST_SESSIONS_SCRIPT] = agentsJson(listed)
        return CliTerminals(computer, OneSession { row }, SessionLocks())
    }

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
    fun aFolderGetsTheProgramItselfAndNoArgument() = runTest {
        val place = TerminalPlace.Folder(COMPUTER, "/home/dev/it's \$(touch x)")
        val terminal = assertNotNull(terminals().open(place, VIEW).getOrNull())
        val (command, size) = opened.single()
        val start = listOf(
            """cd '/home/dev/it'\''s ${'$'}(touch x)' || exit 1""",
            """TERM=xterm-256color exec "${'$'}cli"""",
        )
        assertEquals(start, command.trim().lines().takeLast(2))
        assertEquals(VIEW, size)
        assertTrue(terminal.isSessionOver(), "nothing else runs there")
    }

    @Test
    fun onlyAnAbsoluteFolderIsUsed() = runTest {
        listOf("", "work", "~/work", "-", "../x", "/home/a\u0000b").forEach { folder ->
            val error = terminals().open(TerminalPlace.Folder(COMPUTER, folder), VIEW).errorOrNull()
            assertIs<HostError.Rejected>(assertIs<OpenError.Host>(error).cause, folder)
        }
        assertEquals(emptyList(), opened)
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
    fun theJobIsTheOneThatRunsTheConversationNow() = runTest {
        // The job the app remembers went on with another conversation, and a new job runs the one that is opened.
        val now = listOf(RUNNING.copy(sessionId = "s2"), RUNNING.copy(id = "11bb22cc", pid = 4343L))
        assertNotNull(terminals(RUNNING, now).open(session, VIEW).getOrNull())
        assertTrue(opened.single().first.trim().endsWith("attach 11bb22cc"))
    }

    @Test
    fun aSessionTheAppDoesNotKnowYetIsAttached() = runTest {
        assertNotNull(terminals(row = null, listOf(RUNNING)).open(session, VIEW).getOrNull())
    }

    @Test
    fun aJobThatEndedNextToTheRunningOneDoesNotCount() = runTest {
        val ended = RUNNING.copy(id = "11bb22cc", pid = null)
        assertNotNull(terminals(RUNNING, listOf(ended, RUNNING)).open(session, VIEW).getOrNull())
        assertTrue(opened.single().first.trim().endsWith("attach 99ee0aa8"))
    }

    @Test
    fun nothingIsAttachedUnlessOneJobRunsTheConversationNow() = runTest {
        val cases = listOf(
            emptyList<SessionRow>() to OpenError.NotRunning,
            listOf(RUNNING.copy(sessionId = "s2")) to OpenError.NotRunning,
            listOf(RUNNING.copy(sessionId = null)) to OpenError.NotRunning,
            listOf(RUNNING.copy(pid = null)) to OpenError.NotRunning,
            listOf(RUNNING.copy(kind = "interactive")) to OpenError.HeldElsewhere,
            listOf(RUNNING, RUNNING.copy(kind = "interactive", pid = 4343L)) to OpenError.HeldElsewhere,
        )
        cases.forEach { (listed, error) ->
            assertEquals(error, terminals(RUNNING, listed).open(session, VIEW).errorOrNull())
        }
        val unusable = listOf(
            listOf(RUNNING, RUNNING.copy(id = "11bb22cc", pid = 4343L)),
            listOf(RUNNING.copy(id = null)),
            listOf(RUNNING.copy(id = "x; reboot")),
        )
        unusable.forEach { listed ->
            val error = assertIs<OpenError.Host>(terminals(RUNNING, listed).open(session, VIEW).errorOrNull())
            assertIs<HostError.Rejected>(error.cause)
        }
        assertEquals(emptyList(), opened)
    }

    @Test
    fun aListThatCannotBeReadAttachesNothing() = runTest {
        val terminals = terminals(RUNNING)
        answers[LIST_SESSIONS_SCRIPT] = "not a list"
        assertIs<OpenError.Host>(terminals.open(session, VIEW).errorOrNull())
        answers.remove(LIST_SESSIONS_SCRIPT)
        assertEquals(OpenError.Host(HostError.NotConnected), terminals.open(session, VIEW).errorOrNull())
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
        answers[LIST_SESSIONS_SCRIPT] = agentsJson(listOf(RUNNING))
        val terminals = CliTerminals(computer, OneSession { row }, SessionLocks())
        val terminal = assertNotNull(terminals.open(session, VIEW).getOrNull())
        assertFalse(terminal.isSessionOver(), "it was only left")
        row = null
        assertTrue(terminal.isSessionOver(), "it left the list")
        row = RUNNING.copy(pid = null)
        assertTrue(terminal.isSessionOver())
        val agents = terminals(row).open(TerminalPlace.AgentView(COMPUTER), VIEW).getOrNull()
        assertFalse(assertNotNull(agents).isSessionOver())
    }

    @Test
    fun aSessionIsAttachedOnlyAfterWhatHoldsItsLockHasEnded() = runTest {
        answers[LIST_SESSIONS_SCRIPT] = agentsJson(listOf(RUNNING))
        val locks = SessionLocks()
        val action = locks.of(ref).apply { lock() }
        val opening = async { CliTerminals(computer, OneSession { RUNNING }, locks).open(session, VIEW) }
        runCurrent()
        assertEquals(emptyList(), opened)
        // What the action left behind is read after it, not before.
        answers[LIST_SESSIONS_SCRIPT] = agentsJson(listOf(RUNNING.copy(id = "11bb22cc", pid = 4343L)))
        action.unlock()
        assertNotNull(opening.await().getOrNull())
        assertTrue(opened.single().first.trim().endsWith("attach 11bb22cc"))
    }

    @Test
    fun theLockOfOneSessionDoesNotHoldAnotherOneOrAnotherPlace() = runTest {
        answers[LIST_SESSIONS_SCRIPT] = agentsJson(listOf(RUNNING))
        val locks = SessionLocks()
        locks.of(SessionRef(COMPUTER + 1, ref.sessionId)).lock()
        val terminals = CliTerminals(computer, OneSession { RUNNING }, locks)
        assertNotNull(terminals.open(session, VIEW).getOrNull())
        locks.of(ref).lock()
        assertNotNull(terminals.open(TerminalPlace.AgentView(COMPUTER), VIEW).getOrNull())
    }

    @Test
    fun theLineAttachPrintsFirstIsNotItsScreen() = runTest {
        val terminal = assertNotNull(terminals(RUNNING).open(session, VIEW).getOrNull())
        fun drawn(text: String) = ScreenEmulator(VIEW.columns, VIEW.rows)
            .apply { feed(text.encodeToByteArray()) }.screen()
        assertFalse(terminal.showsProgram(drawn("")))
        assertFalse(terminal.showsProgram(drawn("claude 99ee0aa8 demo\r\n")))
        assertTrue(terminal.showsProgram(drawn("Do you want to proceed?\r\n ❯ 1. Yes")))
    }

    private object SilentChannel : TerminalChannel {
        override val output: Flow<ByteArray> = emptyFlow()

        override suspend fun write(bytes: ByteArray): Outcome<Unit, HostError> = Outcome.Success(Unit)

        override suspend fun resize(size: TerminalSize): Outcome<Unit, HostError> = Outcome.Success(Unit)

        override suspend fun close() = Unit
    }
}
