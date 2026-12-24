package com.vibeskoding.familiar.app.ui.composer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.composer.TestServices
import com.vibeskoding.familiar.app.composer.composerPorts
import com.vibeskoding.familiar.app.composer.entryOf
import com.vibeskoding.familiar.app.composer.testSession
import com.vibeskoding.familiar.app.data.composer.Drafts
import com.vibeskoding.familiar.app.data.composer.OutboxDesk
import com.vibeskoding.familiar.app.data.composer.OutboxStore
import com.vibeskoding.familiar.app.presentation.composer.ComposerPresenter
import com.vibeskoding.familiar.app.presentation.composer.MentionPresenter
import com.vibeskoding.familiar.core.compose.PromptLimits
import com.vibeskoding.familiar.core.design.ControlTokens
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.ContextUse
import com.vibeskoding.familiar.core.session.TurnState
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.composer.MentionSource
import com.vibeskoding.familiar.host.fake.FakeLink
import com.vibeskoding.familiar.host.session.WakeError
import com.vibeskoding.familiar.host.terminal.GuardedAction
import com.vibeskoding.familiar.host.terminal.TypeError
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.toComposeDp
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** More lines than any window of the tests shows. */
private const val LONG_TEXT_LINES = 60

/** The box and the messages on their way, joined to the real outbox; only the computer is played by the test. */
@OptIn(ExperimentalCoroutinesApi::class, ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w360dp-h740dp")
class ComposerDockTest {
    private val dispatcher = StandardTestDispatcher()
    private val scope = CoroutineScope(dispatcher)
    private val services = TestServices(scope, { dispatcher.scheduler.currentTime })
    private val phone = services.platform.phoneState
    private val desk = OutboxDesk(services.composerPorts(), scope, OutboxStore(phone), Drafts(phone, scope, dispatcher))
        .also(OutboxDesk::start)
    private val presenter =
        ComposerPresenter(testSession, desk, services.composerPorts(), scope)
    private val mentions =
        MentionPresenter(testSession, { MentionSource(services.connections) }, { services.sessions }, dispatcher)
    private val field = TextFieldState()

    @get:Rule
    val compose = createComposeRule()

    @After
    fun stop() = scope.cancel()

    private fun show(turn: TurnState = TurnState.Idle, online: Boolean = true) {
        services.feed.turnState.value = turn
        services.connect(online)
        compose.setContent {
            FamiliarTheme {
                Column {
                    OutgoingList(presenter)
                    ComposerDock(presenter, mentions, { field })
                }
            }
        }
        settle()
    }

    private fun settle(millis: Long = PromptLimits.SETTLE_MILLIS) {
        compose.waitForIdle()
        dispatcher.scheduler.advanceTimeBy(millis)
        dispatcher.scheduler.runCurrent()
        compose.waitForIdle()
    }

    private fun type(text: String) = compose.onNodeWithContentDescription("Message").performTextInput(text)

    private fun tap(name: String) {
        compose.onNodeWithContentDescription(name).performClick()
        settle()
    }

    @Test
    fun sendsOnceAndEmptiesTheBoxAtOnce() {
        show()
        compose.onNodeWithContentDescription("Send").assertIsNotEnabled()
        type("hello")
        val send = compose.onNodeWithContentDescription("Send")
        send.assertIsEnabled()
        compose.runOnIdle {
            presenter.send(field)
            presenter.send(field)
        }
        assertEquals("", field.text.toString())
        settle()
        assertEquals(listOf("hello"), services.terminal.typed)
        compose.onNodeWithText("Sent · not in the chat yet").assertIsDisplayed()
    }

    @Test
    fun aRunningTurnOffersStopAndQueueAndTakesNoText() {
        show(TurnState.Working)
        tap("Stop this turn")
        assertEquals(listOf(testSession), services.terminal.interrupted)
        type("later")
        tap("Queue message")
        compose.onNodeWithText("Message queued.").assertIsDisplayed()
        compose.onNodeWithText("Sends when this turn ends.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Send now: later").assertIsNotEnabled()
        assertEquals(emptyList(), services.terminal.typed)
        services.feed.turnState.value = TurnState.Idle
        settle()
        settle()
        assertEquals(listOf("later"), services.terminal.typed)
    }

    @Test
    fun aHardwareEnterDuringATurnHoldsTheMessage() {
        show(TurnState.Working)
        type("now")
        compose.onNode(hasContentDescription("Message")).performKeyInput { pressKey(Key.Enter) }
        settle()
        assertEquals("", field.text.toString())
        compose.onNodeWithText("Sends when this turn ends.").assertIsDisplayed()
        assertEquals(emptyList(), services.terminal.typed)
    }

    @Test
    fun aWaitingMessageCannotBecomeAShellCommand() {
        show(TurnState.Working)
        type("first")
        tap("Queue message")
        tap("Edit: first")
        compose.onNodeWithContentDescription("Edit queued message").performTextReplacement(" !ls")
        settle()
        compose.onNodeWithText("A message cannot start with \"!\": the computer would run it as a command.")
            .assertIsDisplayed()
        compose.onNodeWithText("Save").assertIsNotEnabled()
    }

    @Test
    fun aWaitingCardHoldsTheMessageAndOnlySendNowIsOff() {
        show(TurnState.WaitingForPerson)
        type("held")
        tap("Queue message")
        compose.onNodeWithText("Answer the card first.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Send now: held").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Edit: held").assertIsEnabled()
        tap("Remove: held")
        compose.onNodeWithText("held").assertDoesNotExist()
        services.feed.turnState.value = TurnState.Idle
        settle()
        assertEquals(emptyList(), services.terminal.typed)
    }

    @Test
    fun offlineTheMessageWaitsForTheConnection() {
        show(online = false)
        compose.onNodeWithText("Queue a message · sends when connected").assertIsDisplayed()
        type("wait")
        tap("Send")
        compose.onNodeWithText("Will send when connected").assertIsDisplayed()
        services.connect(online = true)
        settle()
        settle()
        assertEquals(listOf("wait"), services.terminal.typed)
    }

    @Test
    fun aSessionWithoutAProcessStartsForTheMessage() {
        val launch = CompletableDeferred<Unit>()
        services.sessions.current.value = listOf(entryOf(pid = null))
        services.sessions.launch = launch
        show(TurnState.Unknown)
        compose.onNodeWithText("Message…").assertIsDisplayed()
        type("wake up")
        tap("Send")
        compose.onNodeWithText("Starting the session…").assertIsDisplayed()
        services.feed.turnState.value = TurnState.Idle
        launch.complete(Unit)
        settle()
        assertEquals(listOf("wake up"), services.terminal.typed)
    }

    @Test
    fun aSessionThatCannotStartSaysWhyAndKeepsTheText() {
        val reasons = mapOf(
            WakeError.FolderGone to "The folder of this session no longer exists.",
            WakeError.HeldElsewhere to
                "Another program on the computer runs this session. Close it there, then send again.",
            WakeError.Copied(isRemoved = true) to "The computer started a copy instead of this session. " +
                "The copy was empty and is removed. Continue this session on the computer.",
            WakeError.Copied(isRemoved = false) to "The computer started a copy instead of this session, " +
                "and the copy is kept. Continue this session on the computer.",
            WakeError.Host(HostError.NotConnected) to
                "The computer could not start this session. Try again, or open it on the computer.",
        )
        services.sessions.current.value = listOf(entryOf(pid = null))
        show(TurnState.Unknown)
        type("wake up")
        for ((error, reason) in reasons) {
            services.sessions.wakeAnswer = { Outcome.Failure(error) }
            tap(if (services.sessions.woken.isEmpty()) "Send" else "Retry: wake up")
            compose.onNodeWithText("Not sent: the session could not be started.").assertIsDisplayed()
            compose.onNodeWithText(reason).assertIsDisplayed()
        }
        assertEquals(reasons.size, services.sessions.woken.size)
        assertEquals(emptyList(), services.terminal.typed)
    }

    @Test
    fun aSessionTheEditorHoldsCanOnlyBeReadAndFreesItselfWithTheDraft() {
        val free = entryOf(pid = 7)
        show()
        type("my draft")
        services.sessions.current.value =
            listOf(free.copy(row = free.row.copy(name = "Billing", inOtherWindow = true)))
        settle()
        compose.onNodeWithText("Open in Visual Studio Code. You can read it here.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Send").assertDoesNotExist()
        compose.onNodeWithText("How to continue here").performClick()
        compose.onNodeWithText("On Desk, close the chat tab of “Billing”.").assertIsDisplayed()
        compose.onNodeWithText("Got it").performClick()
        services.sessions.current.value = listOf(free)
        settle()
        compose.onNodeWithText("my draft").assertIsDisplayed()
        compose.onNodeWithText("Now running in the background. You can continue here.").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(4_000)
        compose.waitForIdle()
        compose.onNodeWithText("Now running in the background. You can continue here.").assertDoesNotExist()
        tap("Send")
        assertEquals(listOf("my draft"), services.terminal.typed)
    }

    @Test
    fun aSessionOfAnotherProgramNamesTheComputer() {
        val entry = entryOf(pid = 7)
        services.sessions.current.value = listOf(entry.copy(row = entry.row.copy(kind = "interactive")))
        show()
        compose.onNodeWithText("Open in another program on Desk. You can read it here.").assertIsDisplayed()
    }

    @Test
    fun theContextShareShowsItsNumbersAndCompactsOnce() {
        services.feed.use.value = ContextUse(usedTokens = 164_000, limitTokens = 200_000, compactAtTokens = 167_000)
        show(TurnState.Working)
        compose.onNodeWithContentDescription("82% of context used. The context is filling up").performClick()
        compose.onNodeWithText("164,000 of 200,000 tokens").assertIsDisplayed()
        compose.onNodeWithText("The computer compacts by itself at 167,000 tokens.").assertIsDisplayed()
        compose.onNodeWithText("Compact now").performClick()
        settle()
        assertEquals(emptyList(), services.terminal.typed)
        compose.onNodeWithContentDescription("82% of context used. The context is filling up").performClick()
        compose.onNodeWithText("Compact now").assertIsNotEnabled()
        services.feed.turnState.value = TurnState.Idle
        settle()
        assertEquals(listOf("/compact"), services.terminal.typed)
    }

    @Test
    fun withoutNumbersThereIsNoContextShare() {
        show()
        compose.onNodeWithContentDescription("of context used", substring = true).assertDoesNotExist()
        services.feed.use.value = ContextUse(usedTokens = 0, limitTokens = 200_000)
        settle()
        compose.onNodeWithContentDescription("0% of context used").assertIsDisplayed()
    }

    @Test
    fun theModeIsReadOnDemandAndBypassAsksFirst() {
        show()
        compose.onNodeWithContentDescription("Mode unknown").performClick()
        settle()
        compose.onNodeWithText("Asks before edits and commands").assertIsDisplayed()
        compose.onNodeWithText("Bypass").performClick()
        settle()
        compose.onNodeWithText("Rarely asks before it runs a tool. A request can still appear.").assertIsDisplayed()
        compose.onNodeWithText("Switch").performClick()
        settle()
        compose.onNodeWithContentDescription("Mode: Bypass").assertIsDisplayed()
        assertEquals(1, services.terminal.performed.size)
    }

    @Test
    fun withoutAProvenSwitchThereIsNoModeButton() {
        services.terminal.actions.value = emptySet()
        show()
        compose.onNodeWithContentDescription("Mode unknown").assertDoesNotExist()
    }

    private fun typeCommand(text: String) {
        compose.onNodeWithContentDescription("Shell command").performTextInput(text)
    }

    @Test
    fun aMarkInAnEmptyBoxMakesACommandThatRunsOnce() {
        show()
        type("!")
        compose.onNodeWithText("on Desk").assertIsDisplayed()
        typeCommand("git status")
        tap("Run command")
        assertEquals(listOf("!git status"), services.terminal.typed)
        type("next")
        tap("Send")
        assertEquals(listOf("!git status", "next"), services.terminal.typed)
    }

    @Test
    fun noCommandIsOfferedOrSentWhereItIsNotProven() {
        services.terminal.actions.value = GuardedAction.entries.toSet() - GuardedAction.RunCommand
        show()
        type("!git status")
        compose.onNodeWithText("on Desk").assertDoesNotExist()
        tap("Send")
        assertEquals(emptyList(), services.terminal.typed)
        tap("Add to message")
        compose.onNodeWithText("Shell command").assertDoesNotExist()
    }

    @Test
    fun aMarkInsideATextIsOnlyAMark() {
        show()
        type("hello")
        type("!")
        compose.onNodeWithText("on Desk").assertDoesNotExist()
        tap("Send")
        assertEquals(listOf("hello!"), services.terminal.typed)
    }

    @Test
    fun aPastedCommandOfManyLinesWarnsAndTheChipMakesItAMessage() {
        show()
        type("!cd app\nmake")
        compose.onNodeWithText("These 2 lines run as a shell command on Desk. Check them before you send.")
            .assertIsDisplayed()
        compose.onNodeWithContentDescription("Shell. Tap to write a message instead").performClick()
        settle()
        compose.onNodeWithText("on Desk").assertDoesNotExist()
        tap("Send")
        assertEquals(listOf("cd app\nmake"), services.terminal.typed)
    }

    @Test
    fun aCommandWaitsForTheTurnButNeverForAConnection() {
        show(TurnState.Working)
        type("!make")
        compose.onNodeWithText("Runs when the turn ends").assertIsDisplayed()
        services.connect(online = false)
        settle()
        compose.onNodeWithText("A shell command is never queued offline.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Run command").assertIsNotEnabled()
        services.connect(online = true)
        settle()
        tap("Queue command")
        assertEquals(emptyList(), services.terminal.typed)
        services.feed.turnState.value = TurnState.Idle
        settle()
        assertEquals(listOf("!make"), services.terminal.typed)
    }

    @Test
    fun theShellClosesWhereItIsNoLongerProven() {
        show()
        type("!")
        compose.onNodeWithText("on Desk").assertIsDisplayed()
        typeCommand("make")
        services.terminal.actions.value = GuardedAction.entries.toSet() - GuardedAction.RunCommand
        settle()
        compose.onNodeWithText("on Desk").assertDoesNotExist()
        tap("Send")
        assertEquals(listOf("make"), services.terminal.typed)
    }

    @Test
    fun theShellOfOneSessionIsNotCarriedToAnother() {
        var shown by mutableStateOf(presenter)
        services.connect(true)
        compose.setContent { FamiliarTheme { ComposerDock(shown, mentions, { field }) } }
        settle()
        type("!")
        compose.onNodeWithText("on Desk").assertIsDisplayed()
        shown = ComposerPresenter(testSession, desk, services.composerPorts(), scope)
        settle()
        compose.onNodeWithText("on Desk").assertDoesNotExist()
    }

    @Test
    fun theMenuOpensTheShellAndBackspaceLeavesIt() {
        show()
        tap("Add to message")
        compose.onNodeWithText("Shell command").performClick()
        settle()
        val field = compose.onNodeWithContentDescription("Shell command")
        field.performClick()
        field.performKeyInput { pressKey(Key.Backspace) }
        settle()
        compose.onNodeWithContentDescription("Message").assertIsDisplayed()
    }

    @Test
    fun anUnconfirmedMessageAsksBeforeItGoesAgain() {
        services.terminal.onSubmit = { _, _ -> Outcome.Failure(TypeError.Uncertain) }
        show()
        type("maybe")
        tap("Send")
        compose.onNodeWithText("Not confirmed. Check the chat before sending it again.").assertIsDisplayed()
        settle(PromptLimits.HOLD_MILLIS)
        assertEquals(1, services.terminal.typed.size)
        tap("Retry: maybe")
        assertEquals(2, services.terminal.typed.size)
    }

    @Test
    fun aDraftOnTheComputerIsNamedAndKept() {
        services.terminal.onSubmit = { _, _ -> Outcome.Failure(TypeError.TypedElsewhere("theirs")) }
        show()
        type("mine")
        tap("Send")
        compose.onNodeWithText("Someone typed a draft on the computer. The message waits until that box is empty.")
            .assertIsDisplayed()
        compose.onNodeWithText("Queued").assertIsDisplayed()
    }

    @Test
    fun editChangesTheWaitingMessageOnly() {
        show(TurnState.Working)
        type("first")
        tap("Queue message")
        type("draft")
        tap("Edit: first")
        compose.onNodeWithContentDescription("Edit queued message").performTextInput(" better")
        compose.onNodeWithText("Save").performClick()
        settle()
        assertEquals("draft", field.text.toString())
        services.feed.turnState.value = TurnState.Idle
        settle()
        settle()
        assertEquals(listOf("first better"), services.terminal.typed)
    }

    @Test
    fun aMessageSentWhileItIsEditedCannotBeSaved() {
        show(TurnState.Working)
        type("first")
        tap("Queue message")
        tap("Edit: first")
        services.feed.turnState.value = TurnState.Idle
        settle()
        settle()
        compose.onNodeWithText("This message was already sent.").assertIsDisplayed()
        compose.onNodeWithText("Save").assertIsNotEnabled()
    }

    @Test
    fun exitDetachesAndTypesNothing() {
        show()
        type("/exit")
        tap("Send")
        compose.onNodeWithText("Detached. The session keeps running.").assertIsDisplayed()
        assertEquals(emptyList(), services.terminal.typed)
        assertEquals("", field.text.toString())
    }

    @Test
    fun noButtonOfTheFooterIsCutInANarrowOrLowWindow() {
        val size = mutableStateOf(300 to 400)
        services.feed.turnState.value = TurnState.Working
        services.feed.use.value = ContextUse(usedTokens = 164_000, limitTokens = 200_000, compactAtTokens = null)
        compose.setContent {
            FamiliarTheme {
                Box(Modifier.requiredSize(size.value.first.dp, size.value.second.dp).testTag("window")) {
                    ComposerDock(presenter, mentions, { field })
                }
            }
        }
        settle()
        type(List(LONG_TEXT_LINES) { "line $it" }.joinToString("\n"))
        for (window in listOf(300 to 400, 360 to 160, 300 to 140)) {
            size.value = window
            settle()
            val edge = compose.onNodeWithTag("window").getUnclippedBoundsInRoot()
            for (name in listOf("Add to message", "Mode unknown", "Stop this turn", "Queue message")) {
                val button = compose.onNodeWithContentDescription(name).getUnclippedBoundsInRoot()
                val side = ControlTokens.composerFooter.toComposeDp()
                assertEquals(side, button.right - button.left, "$name in $window")
                assertTrue(button.left >= edge.left && button.right <= edge.right, "$name in $window")
                assertTrue(button.bottom <= edge.bottom && button.bottom - button.top == side, "$name in $window")
            }
        }
    }

    @Test
    fun aSideQuestionStaysInTheBoxAndNeverReachesTheSession() {
        show()
        type("/btw what is this")
        tap("Send")
        compose.onNodeWithText("Side questions are not available here. Use /btw in the Terminal.").assertIsDisplayed()
        assertEquals("/btw what is this", field.text.toString())
        assertEquals(emptyList(), services.terminal.typed)
    }

    @Test
    fun aMessageThatWouldRunAsACommandStaysInTheBox() {
        show()
        type(" !ls")
        tap("Send")
        compose.onNodeWithText("A message cannot start with \"!\": the computer would run it as a command.")
            .assertIsDisplayed()
        assertEquals(" !ls", field.text.toString())
        assertEquals(emptyList(), services.terminal.typed)
    }

    @Test
    fun aHardwareEnterSendsAndShiftEnterDoesNot() {
        show()
        type("one")
        val box = compose.onNode(hasContentDescription("Message"))
        box.performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Enter) } }
        settle()
        assertEquals("one\n", field.text.toString())
        box.performKeyInput { pressKey(Key.Enter) }
        settle()
        assertEquals(listOf("one"), services.terminal.typed)
    }

    @Test
    fun aLongMessageIsFoldedAfterSixLines() {
        show(TurnState.Working)
        val lines = (1..6).joinToString("\n") { "line $it" }
        type(lines)
        tap("Queue message")
        compose.onNodeWithText("Show more").assertDoesNotExist()
        tap("Remove: ${lines.replace('\n', ' ')}")
        type("$lines\nline 7")
        tap("Queue message")
        compose.onNodeWithText("Show more").performClick()
        compose.onNodeWithText("Show less").assertIsDisplayed()
    }

    @Test
    fun aTypedAtMarkFindsAFileAndPutsItsPathIn() {
        val names = listOf("./src/Main.kt", "./docs/my notes.md", "./.env", "./src/", "./docs/")
        services.connections.links[1L] = FakeLink(lines = names)
        show()
        type("read ")
        type("@")
        settle()
        compose.onNodeWithText("Main.kt").assertIsDisplayed()
        compose.onNodeWithText(".env").assertDoesNotExist()
        compose.onNodeWithContentDescription("File name").performTextInput("notes")
        settle()
        compose.onNodeWithText("Main.kt").assertDoesNotExist()
        compose.onNodeWithText("my notes.md").performClick()
        settle()
        assertEquals("""read @"docs/my notes.md" """, field.text.toString())
        assertEquals(emptyList(), services.terminal.typed, "a mention is only text")
    }

    @Test
    fun thePlusMenuMentionsAtTheCursorAndAnAddressDoesNot() {
        show()
        type("a@b")
        settle()
        compose.onNodeWithText("Mention a file or folder").assertDoesNotExist()
        tap("Add to message")
        compose.onNodeWithText("Mention a file").performClick()
        settle()
        compose.onNodeWithText("The files could not be listed.").assertIsDisplayed()
        services.connections.links[1L] = FakeLink(lines = listOf("./x.txt"))
        compose.onNodeWithText("Retry").performClick()
        settle()
        compose.onNodeWithText("x.txt").performClick()
        settle()
        assertEquals("a@b @x.txt ", field.text.toString())
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1000dp-h700dp")
    fun worksInAWideWindow() {
        show(TurnState.Working)
        type("wide")
        listOf("Stop this turn", "Queue message").forEach {
            compose.onNodeWithContentDescription(it).assertIsDisplayed()
        }
        services.feed.turnState.value = TurnState.Idle
        settle()
        tap("Send")
        assertEquals(listOf("wide"), services.terminal.typed)
    }

    @Test
    @Config(sdk = [36], qualifiers = "in-w320dp-h640dp")
    fun speaksIndonesianOnASmallPhone() {
        show(TurnState.Working)
        compose.onNodeWithContentDescription("Pesan").performTextInput("halo")
        listOf("Hentikan giliran ini", "Antrekan pesan").forEach {
            compose.onNodeWithContentDescription(it).assertIsDisplayed()
        }
    }
}
