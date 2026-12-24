package com.vibeskoding.familiar.app.terminal

import com.vibeskoding.familiar.app.presentation.terminal.REOPEN_PAUSE
import com.vibeskoding.familiar.app.presentation.terminal.RESIZE_QUIET
import com.vibeskoding.familiar.app.presentation.terminal.TerminalModel
import com.vibeskoding.familiar.app.presentation.terminal.TerminalPhase
import com.vibeskoding.familiar.app.presentation.terminal.TerminalPorts
import com.vibeskoding.familiar.app.presentation.terminal.TerminalProblem
import com.vibeskoding.familiar.app.presentation.terminal.TerminalQuestion
import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.connection.OfflineReason
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.terminal.TerminalKey
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.fake.FakeConnections
import com.vibeskoding.familiar.host.terminal.OpenError
import com.vibeskoding.familiar.host.terminal.TerminalPlace
import com.vibeskoding.familiar.host.terminal.TerminalSize
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

private const val COMPUTER = 1L
private val LINK_LOST = Outcome.Failure(OpenError.Host(HostError.NotConnected))

@OptIn(ExperimentalCoroutinesApi::class)
class TerminalModelTest {
    private val connections = Connections()
    private val phone = FakePhone()

    private lateinit var display: ScreenDisplay

    private fun model(opener: FakeOpener): TerminalModel =
        TerminalModel(TerminalPlace.AgentView(COMPUTER), TerminalPorts(opener, connections, phone)) { events ->
            ScreenDisplay(events).also { display = it }
        }

    private fun TestScope.shown(opener: FakeOpener): TerminalModel =
        model(opener).also { backgroundScope.launch { it.run() } }.also { runCurrent() }

    private fun TestScope.live(terminal: FakeTerminal): TerminalModel {
        val model = shown(FakeOpener(Outcome.Success(terminal)))
        terminal.prints("ready")
        runCurrent()
        return model
    }

    private fun connectionIs(state: ConnectionState) {
        connections.fake.current.value = mapOf(COMPUTER to state)
    }

    @Test
    fun itIsLiveOnceTheProgramDrew() = runTest {
        val terminal = FakeTerminal()
        val opener = FakeOpener(Outcome.Success(terminal))
        val model = shown(opener)
        assertEquals(TerminalPhase.Attaching, model.ui.value.phase)
        assertEquals(TerminalSize(80, 24), opener.opened.single().second)
        terminal.prints("hello \u2713")
        runCurrent()
        assertEquals(TerminalPhase.Live, model.ui.value.phase)
        assertEquals("hello \u2713", display.text.value)
    }

    @Test
    fun keysReachTheProgramInOrder() = runTest {
        val terminal = FakeTerminal()
        live(terminal)
        display.press(TerminalKey.Escape)
        display.toggleCtrl()
        display.press(TerminalKey.Left)
        display.events.typed("\u65E5\uD83D\uDE00".encodeToByteArray())
        runCurrent()
        assertEquals(listOf("<Escape>", "<Ctrl-Left>", "\u65E5\uD83D\uDE00"), terminal.typed)
    }

    @Test
    fun aKeyWithoutAScreenIsDroppedAndNotKeptForTheNextOne() = runTest {
        val first = FakeTerminal()
        val second = FakeTerminal()
        val model = shown(FakeOpener(Outcome.Success(first), Outcome.Success(second)))
        display.press(TerminalKey.Escape)
        runCurrent()
        first.prints("a")
        first.ends()
        runCurrent()
        assertEquals(TerminalPhase.Ended, model.ui.value.phase)
        display.press(TerminalKey.Tab)
        model.attachAgain()
        second.prints("b")
        runCurrent()
        assertEquals(TerminalPhase.Live, model.ui.value.phase)
        assertEquals(emptyList(), first.typed + second.typed)
        assertEquals(1, first.closes)
    }

    @Test
    fun manySizesInAMomentAreToldOnce() = runTest {
        val terminal = FakeTerminal()
        live(terminal)
        (1..10).forEach { step ->
            display.events.resized(TerminalSize(80 + step, 24))
            advanceTimeBy(10.milliseconds)
        }
        advanceTimeBy(RESIZE_QUIET - 10.milliseconds)
        assertEquals(emptyList(), terminal.sizes)
        advanceTimeBy(1.milliseconds)
        assertEquals(listOf(TerminalSize(90, 24)), terminal.sizes)
    }

    @Test
    fun theSizeItHadIsNotToldAgain() = runTest {
        val terminal = FakeTerminal()
        live(terminal)
        display.events.resized(TerminalSize(40, 24))
        display.events.resized(TerminalSize(80, 24))
        advanceTimeBy(RESIZE_QUIET * 2)
        assertEquals(emptyList(), terminal.sizes)
    }

    @Test
    fun aBrokenConnectionAttachesAgainWithTheNewSizeAndKeepsWhatWasDrawn() = runTest {
        val broken = FakeTerminal(endsByItself = false)
        val next = FakeTerminal()
        val opener = FakeOpener(Outcome.Success(broken), Outcome.Success(next))
        val model = shown(opener)
        broken.prints("before")
        connectionIs(ConnectionState.Reconnecting(1, 0))
        broken.ends()
        runCurrent()
        assertEquals(TerminalPhase.Reconnecting, model.ui.value.phase)
        assertEquals("before", display.text.value)
        display.events.resized(TerminalSize(60, 10))
        advanceTimeBy(REOPEN_PAUSE * 2)
        assertEquals(1, opener.opened.size)
        connectionIs(ConnectionState.Online(0))
        next.prints(" after")
        runCurrent()
        assertEquals(TerminalPhase.Live, model.ui.value.phase)
        assertEquals(TerminalSize(60, 10), opener.opened.last().second)
        assertEquals(1, broken.closes)
    }

    @Test
    fun aConnectionThatIsStillListedAsLiveIsNotAskedWithoutAPause() = runTest {
        connectionIs(ConnectionState.Online(0))
        val opener = FakeOpener(LINK_LOST, LINK_LOST, LINK_LOST)
        shown(opener)
        assertEquals(1, opener.opened.size)
        advanceTimeBy(REOPEN_PAUSE)
        runCurrent()
        assertEquals(2, opener.opened.size)
    }

    @Test
    fun withoutAutomaticTriesThePersonConnects() = runTest {
        connectionIs(ConnectionState.Offline(OfflineReason.entries.first()))
        val terminal = FakeTerminal()
        val opener = FakeOpener(LINK_LOST, Outcome.Success(terminal))
        val model = shown(opener)
        advanceTimeBy(REOPEN_PAUSE * 3)
        assertEquals(TerminalPhase.Offline, model.ui.value.phase)
        assertEquals(0, connections.retries)
        model.attachAgain()
        runCurrent()
        assertEquals(1, connections.retries)
        connectionIs(ConnectionState.Online(0))
        terminal.prints("x")
        runCurrent()
        assertEquals(TerminalPhase.Live, model.ui.value.phase)
    }

    @Test
    fun aRefusalSaysWhyAndIsTriedAgainOnlyByThePerson() = runTest {
        val reasons = mapOf(
            OpenError.HeldElsewhere to TerminalProblem.HeldElsewhere,
            OpenError.NotRunning to TerminalProblem.NotRunning,
            OpenError.Host(HostError.TimedOut) to TerminalProblem.Failed,
        )
        reasons.forEach { (error, problem) ->
            val opener = FakeOpener(Outcome.Failure(error), Outcome.Failure(error))
            val model = shown(opener)
            advanceTimeBy(REOPEN_PAUSE * 5)
            assertEquals(TerminalPhase.Refused(problem), model.ui.value.phase)
            assertEquals(1, opener.opened.size)
            model.attachAgain()
            runCurrent()
            assertEquals(2, opener.opened.size)
        }
    }

    @Test
    fun theClipboardIsWrittenOnlyAfterAYes() = runTest {
        val terminal = FakeTerminal()
        val model = live(terminal)
        terminal.prints("\u001B]52;c;${"aGk="}\u0007")
        terminal.prints("\u001B]52;c;${"bm8="}\u0007")
        runCurrent()
        val asked = TerminalQuestion.CopyText("hi")
        assertEquals(asked, model.ui.value.question, "the open question is not replaced")
        assertEquals(emptyList(), phone.copied)
        model.questions.allow(asked)
        assertEquals(listOf("hi"), phone.copied)
        assertNull(model.ui.value.question)
    }

    @Test
    fun aNoWritesNothing() = runTest {
        val terminal = FakeTerminal()
        val model = live(terminal)
        terminal.prints("\u001B]52;c;aGk=\u0007")
        runCurrent()
        model.questions.dismiss(TerminalQuestion.CopyText("hi"))
        assertNull(model.ui.value.question)
        assertEquals(emptyList(), phone.copied)
    }

    @Test
    fun queriesTitlesAndClipboardReadsNeverReachTheDisplay() = runTest {
        val terminal = FakeTerminal()
        val model = live(terminal)
        val before = display.given.toString()
        terminal.prints("\u001B]52;c;?\u0007\u001B]0;owned\u0007\u001B[6n\u001B[c\u001B[>q\u001BP+q544e\u001B\\")
        runCurrent()
        assertEquals(before, display.given.toString())
        assertNull(model.ui.value.question)
    }

    @Test
    fun aLinkIsOpenedAfterItsAddressWasShown() = runTest {
        val model = live(FakeTerminal())
        val refused = listOf("http://a.example", "https://good.example@evil.example/", "intent://x", "")
        refused.forEach(model.questions::linkTapped)
        assertNull(model.ui.value.question)
        model.questions.linkTapped("https://a.example/x")
        val asked = TerminalQuestion.OpenLink("https://a.example/x")
        assertEquals(asked, model.ui.value.question)
        assertEquals(emptyList(), phone.links)
        model.questions.allow(asked)
        assertEquals(listOf("https://a.example/x"), phone.links)
    }

    @Test
    fun pasteTakesTheClipboardWhenThereIsText() = runTest {
        val model = live(FakeTerminal())
        model.paste()
        phone.clipboard = "two\nlines"
        model.paste()
        assertEquals(listOf("two\nlines"), display.pasted)
    }

    @Test
    fun aPasswordGoesOnlyToTheProgram() = runTest {
        val terminal = FakeTerminal()
        val model = live(terminal)
        assertFalse(model.ui.value.wantsPassword)
        terminal.prints("\r\n[sudo] password for me: ")
        runCurrent()
        assertTrue(model.ui.value.wantsPassword)
        model.password.submit("ca\u00F1ary")
        assertFalse(model.ui.value.wantsPassword, "it closes before the program says anything")
        runCurrent()
        assertEquals(listOf("ca\u00F1ary\r"), terminal.typed)
        assertFalse("ary" in model.ui.value.toString() + display.given)
    }

    @Test
    fun aWrongPasswordIsAskedAgainAlsoInOneBurst() = runTest {
        val terminal = FakeTerminal()
        val model = live(terminal)
        terminal.prints("\r\nPassword: ")
        runCurrent()
        model.password.submit("x")
        terminal.prints("\r\nSorry, try again.\r\nPassword: ")
        runCurrent()
        assertTrue(model.ui.value.wantsPassword)
    }

    @Test
    fun aClosedFieldStaysClosedForThatPrompt() = runTest {
        val terminal = FakeTerminal()
        val model = live(terminal)
        terminal.prints("\r\nPassword: ")
        runCurrent()
        model.password.close()
        terminal.prints("\u001B[0m")
        runCurrent()
        assertFalse(model.ui.value.wantsPassword)
        assertEquals(emptyList(), terminal.typed)
    }

    @Test
    fun theFieldClosesWithTheTerminal() = runTest {
        val terminal = FakeTerminal()
        val model = live(terminal)
        terminal.prints("\r\nPassword: ")
        terminal.ends()
        runCurrent()
        assertFalse(model.ui.value.wantsPassword)
        model.password.submit("late")
        assertEquals(emptyList(), terminal.typed)
    }

    @Test
    fun leavingDetachesOnce() = runTest {
        val terminal = FakeTerminal()
        val model = model(FakeOpener(Outcome.Success(terminal)))
        val running = backgroundScope.launch { model.run() }
        terminal.prints("x")
        runCurrent()
        running.cancelAndJoin()
        assertEquals(1, terminal.closes)
        display.press(TerminalKey.Tab)
        runCurrent()
        assertEquals(emptyList(), terminal.typed)
    }

    private class Connections(val fake: FakeConnections = FakeConnections()) : HostConnections by fake {
        var retries = 0

        override suspend fun retry(computerId: Long) {
            retries++
        }
    }
}
