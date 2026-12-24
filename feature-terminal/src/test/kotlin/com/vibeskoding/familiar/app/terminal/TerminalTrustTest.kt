package com.vibeskoding.familiar.app.terminal

import com.vibeskoding.familiar.app.presentation.terminal.RESIZE_QUIET
import com.vibeskoding.familiar.app.presentation.terminal.TerminalModel
import com.vibeskoding.familiar.app.presentation.terminal.TerminalPhase
import com.vibeskoding.familiar.app.presentation.terminal.TerminalPorts
import com.vibeskoding.familiar.app.presentation.terminal.TrustStep
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.terminal.TerminalKey
import com.vibeskoding.familiar.host.fake.FakeConnections
import com.vibeskoding.familiar.host.fake.FakeSessionDirectory
import com.vibeskoding.familiar.host.terminal.FolderTrust
import com.vibeskoding.familiar.host.terminal.TerminalPlace
import com.vibeskoding.familiar.host.terminal.TerminalSize
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val QUESTION = "TRUST? (y/n)"
private val ENTER = byteArrayOf(0x0D)
private val FOLDER = TerminalPlace.Folder(1, "/work")
private const val READY = "\u001B[2J\u001B[HREADY"

/** US-043 and TE-39: the app explains the question for trust and moves on after it, and never types an answer. */
@OptIn(ExperimentalCoroutinesApi::class)
class TerminalTrustTest {
    private val terminal = FakeTerminal()
    private lateinit var display: ScreenDisplay

    private fun TestScope.shown(output: String, place: TerminalPlace = TerminalPlace.AgentView(1)): TerminalModel {
        val opener = FakeOpener(Outcome.Success(terminal))
        val ports = TerminalPorts(opener, FakeConnections(), FakeSessionDirectory(), FakePhone())
        val model = TerminalModel(place, ports) { events ->
            ScreenDisplay(events).also { display = it }
        }
        backgroundScope.launch { model.run() }
        prints(output)
        return model
    }

    private fun TestScope.prints(output: String) {
        terminal.prints(output)
        runCurrent()
    }

    private val TerminalModel.step get() = ui.value.trust

    @Test
    fun noKeyReachesTheQuestionBeforeThePersonOpensIt() = runTest {
        val model = shown(QUESTION)
        assertEquals(TrustStep.Explain, model.step)
        display.press(TerminalKey.Tab)
        runCurrent()
        assertEquals(emptyList(), terminal.typed)
        model.trust.answer()
        runCurrent()
        assertEquals(TrustStep.Answer, model.step)
        assertEquals(emptyList(), terminal.typed, "opening it answers nothing")
        display.press(TerminalKey.Tab)
        runCurrent()
        assertEquals(listOf("<Tab>"), terminal.typed)
    }

    @Test
    fun aKeyThatWaitedDoesNotAnswerTheQuestion() = runTest {
        val model = shown("hello\r\n")
        val stall = CompletableDeferred<Unit>()
        terminal.stall = stall
        display.press(TerminalKey.Tab)
        runCurrent()
        display.press(TerminalKey.Escape)
        prints(QUESTION)
        assertEquals(TrustStep.Explain, model.step)
        stall.complete(Unit)
        runCurrent()
        assertEquals(listOf("<Tab>"), terminal.typed)
    }

    @Test
    fun theSessionThatGoesOnWasAccepted() = runTest {
        val model = shown(QUESTION)
        model.trust.answer()
        prints("\r\nstarting")
        assertEquals(TrustStep.Answer, model.step)
        prints(READY)
        assertEquals(TrustStep.Accepted, model.step)
        model.trust.finished()
        assertNull(model.step)
        prints("\r\n$QUESTION")
        assertNull(model.step, "nothing is read once the program takes messages")
    }

    @Test
    fun anOrdinarySessionHasNoStep() = runTest {
        val model = shown(READY)
        assertNull(model.step)
        terminal.isOver = true
        terminal.ends()
        runCurrent()
        assertNull(model.step)
        assertEquals(TerminalPhase.Ended, model.ui.value.phase)
    }

    @Test
    fun theSessionThatIsOverWasDeclined() = runTest {
        val model = shown(QUESTION)
        model.trust.answer()
        terminal.isOver = true
        terminal.ends()
        runCurrent()
        assertEquals(TrustStep.Declined, model.step)
    }

    @Test
    fun leavingTheTerminalDeclinesNothing() = runTest {
        val model = shown(QUESTION)
        model.trust.answer()
        terminal.ends()
        runCurrent()
        assertNull(model.step)
        assertEquals(TerminalPhase.Ended, model.ui.value.phase)
    }

    @Test
    fun theTerminalOfAFolderExplainsTheQuestionAndNeedsNoSession() = runTest {
        terminal.isOver = true
        val model = shown("starting", FOLDER)
        assertEquals(TrustStep.Expected, model.step)
        prints("\r\n$QUESTION")
        assertEquals(TrustStep.Explain, model.step)
        display.press(TerminalKey.Tab)
        runCurrent()
        assertEquals(emptyList(), terminal.typed)
        model.trust.answer()
        prints(READY)
        assertEquals(TrustStep.Accepted, model.step)
        assertEquals(emptyList(), terminal.typed)
    }

    @Test
    fun aFolderThatIsTrustedAlreadyNeedsNoAnswer() = runTest {
        assertEquals(TrustStep.Accepted, shown(READY, FOLDER).step)
    }

    @Test
    fun aQuestionTheAppDoesNotKnowIsStillAnsweredByThePerson() = runTest {
        shown("Some other words [y/n]", FOLDER)
        display.press(TerminalKey.Tab)
        runCurrent()
        assertEquals(listOf("<Tab>"), terminal.typed)
    }

    @Test
    fun aProgramThatEndsBeforeAnyQuestionLeavesItsWordsOnTheScreen() = runTest {
        terminal.isOver = true
        val model = shown("no such folder", FOLDER)
        terminal.ends()
        runCurrent()
        assertEquals(TrustStep.Expected, model.step)
        assertEquals(TerminalPhase.Ended, model.ui.value.phase)
    }

    @Test
    fun theQuestionIsReadAtTheSizeTheProgramDraws() = runTest {
        val model = shown("hello")
        display.events.resized(TerminalSize(columns = 12, rows = 5))
        advanceTimeBy(RESIZE_QUIET * 2)
        // Its first line fills the narrower screen, so on the old one the question would not stand alone.
        prints("\u001B[2J\u001B[H" + "x".repeat(12) + QUESTION)
        assertEquals(TrustStep.Explain, model.step)
    }

    @Test
    fun noKeyGoesBeforeTheSessionShowsItsScreen() = noKeyGoesEarlyIn(TerminalPlace.AgentView(1))

    @Test
    fun noKeyGoesBeforeTheFolderShowsItsScreen() = noKeyGoesEarlyIn(FOLDER)

    private fun noKeyGoesEarlyIn(place: TerminalPlace) = runTest {
        val model = shown("\u001B[?2004h", place)
        model.typed(ENTER)
        prints("attaching demo\r\n")
        // Typed ahead of the dialog: it must be dropped, not kept for it.
        model.typed(ENTER)
        prints("\u001B[?2026h$QUESTION")
        model.typed(ENTER)
        runCurrent()
        assertEquals(emptyList(), terminal.typed, "nothing of a frame that is being drawn")
        prints("\u001B[?2026l")
        assertEquals(TrustStep.Explain, model.step)
        model.trust.answer()
        assertEquals(emptyList(), terminal.typed)
        display.press(TerminalKey.Tab)
        runCurrent()
        assertEquals(listOf("<Tab>"), terminal.typed)
    }

    @Test
    fun aQuestionAfterTheProgramTookMessagesIsNotTheOneForTrust() = runTest {
        val model = shown("hello")
        model.trust.saw(FolderTrust.Settled)
        model.trust.saw(FolderTrust.Asked)
        assertNull(model.step)
    }
}
