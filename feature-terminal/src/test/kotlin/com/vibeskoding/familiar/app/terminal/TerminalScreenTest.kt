package com.vibeskoding.familiar.app.terminal

import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.presentation.terminal.PasswordPrompt
import com.vibeskoding.familiar.app.presentation.terminal.TerminalPhase
import com.vibeskoding.familiar.app.presentation.terminal.TerminalProblem
import com.vibeskoding.familiar.app.presentation.terminal.TerminalQuestion
import com.vibeskoding.familiar.app.presentation.terminal.TerminalTextSize
import com.vibeskoding.familiar.app.ui.terminal.PasswordActions
import com.vibeskoding.familiar.app.ui.terminal.TerminalActions
import com.vibeskoding.familiar.app.ui.terminal.TerminalPlaces
import com.vibeskoding.familiar.app.ui.terminal.TerminalQuestionDialog
import com.vibeskoding.familiar.app.ui.terminal.TerminalScreen
import com.vibeskoding.familiar.app.ui.terminal.TerminalScreenUi
import com.vibeskoding.familiar.core.layout.WidthClass
import com.vibeskoding.familiar.core.terminal.TerminalKey
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val SCREEN = "what the program drew"
private val KEYS = listOf("Escape", "Tab", "Shift Tab", "Control", "Up", "Down", "Left", "Right")

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class TerminalScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val done = mutableListOf<String>()
    private val session = TerminalPlaces({ done += "back" }, { done += "chat" }, { done += "files" })
    private val live = TerminalScreenUi(
        title = "Fix the build",
        phase = TerminalPhase.Live,
        textSize = TerminalTextSize.Default,
        isCtrlHeld = false,
        hasKeyboard = false,
        passwordPrompt = null,
    )
    private val password = PasswordActions(
        onSubmit = { prompt, text -> done += "password ${prompt.line} $text" },
        onClose = { done += "close ${it.line}" },
    )
    private val actions = TerminalActions(
        onKey = { done += it.name },
        onCtrl = { done += "ctrl" },
        onPaste = { done += "paste" },
        onTextSize = { done += "text ${it.size.value}" },
        onAgain = { done += "again" },
    )

    private fun show(
        ui: TerminalScreenUi = live,
        width: WidthClass = WidthClass.Compact,
        places: TerminalPlaces = session,
    ) = compose.setContent {
        TerminalScreen(ui, places, actions, password, width = width) { BasicText(SCREEN, it) }
    }

    private fun tap(label: String) = compose.onNodeWithContentDescription(label).performClick()

    /** The bar holds these icons and no other; the extra keys are the only other controls. */
    private fun assertBar(vararg labels: String) {
        labels.forEach { compose.onNodeWithContentDescription(it).assertIsDisplayed() }
        compose.onAllNodes(hasClickAction()).assertCountEquals(labels.size + KEYS.size)
    }

    @Test
    fun aPhoneHasBackTheToggleAndTheMenu() {
        show()
        assertBar("Back", "Terminal", "Terminal options")
        compose.onNodeWithText(SCREEN).assertIsDisplayed()
        compose.onNodeWithText("Fix the build").assertIsDisplayed()
    }

    @Test
    fun aSmallTabletAlsoHasFiles() {
        show(width = WidthClass.Medium)
        assertBar("Back", "Terminal", "Files", "Terminal options")
        tap("Files")
        tap("Terminal")
        assertEquals(listOf("files", "chat"), done)
    }

    @Test
    fun aWideWindowHasTheHeaderOfAPane() {
        show(width = WidthClass.Expanded)
        assertBar("Close terminal", "Terminal options")
        tap("Close terminal")
        assertEquals(listOf("back"), done)
    }

    @Test
    fun theAgentViewHasNoChatAndNoFiles() {
        show(width = WidthClass.Medium, places = TerminalPlaces({ done += "back" }, null, null))
        assertBar("Back", "Terminal options")
    }

    @Test
    fun theEightKeysAreInOneRowAndTyped() {
        show()
        val tops = KEYS.map { compose.onNodeWithContentDescription(it).fetchSemanticsNode().boundsInRoot }
        assertEquals(1, tops.map { it.top }.toSet().size)
        assertEquals(tops.sortedBy { it.left }, tops)
        KEYS.forEach(::tap)
        val keys = listOf(TerminalKey.Up, TerminalKey.Down, TerminalKey.Left, TerminalKey.Right).map { it.name }
        assertEquals(listOf("Escape", "Tab", "BackTab", "ctrl") + keys, done)
    }

    @Test
    fun theExtraKeysAreEasyToHitAndTakeLittleRoom() {
        show()
        val key = compose.onNodeWithContentDescription("Escape").fetchSemanticsNode()
        val terminal = compose.onNodeWithText(SCREEN).fetchSemanticsNode().boundsInRoot
        val density = compose.density.density
        assertEquals(48f, key.boundsInRoot.height / density)
        assertEquals(29f, (key.boundsInRoot.bottom - terminal.bottom) / density)
    }

    @Test
    fun heldCtrlIsShown() {
        show(live.copy(isCtrlHeld = true))
        compose.onNodeWithContentDescription("Control").assertIsOn()
    }

    @Test
    fun aRealKeyboardTakesTheRowAway() {
        show(live.copy(hasKeyboard = true))
        KEYS.forEach { compose.onNodeWithContentDescription(it).assertDoesNotExist() }
    }

    @Test
    fun theMenuHoldsTheRest() {
        show()
        listOf("Paste", "Page up", "Page down", "Larger text", "Smaller text").forEach { label ->
            tap("Terminal options")
            compose.onNodeWithText(label).assertIsEnabled().performClick()
        }
        assertEquals(listOf("paste", "PageUp", "PageDown", "text 13.0", "text 11.0"), done)
    }

    @Test
    fun theLastTextSizeIsNotOffered() {
        val largest = generateSequence(TerminalTextSize.Default) { it.larger().takeIf { _ -> it.canGrow } }.last()
        show(live.copy(textSize = largest))
        tap("Terminal options")
        compose.onNodeWithText("Larger text").assertIsNotEnabled()
        compose.onNodeWithText("Smaller text").assertIsEnabled()
    }

    @Test
    fun attachingSaysSo() = assertStatus(TerminalPhase.Attaching, "Attaching to the session\u2026", null)

    @Test
    fun reconnectingSaysThatOutputIsPaused() =
        assertStatus(TerminalPhase.Reconnecting, "Reconnecting\u2026 Output is paused.", null)

    @Test
    fun offlineOffersToConnect() = assertStatus(TerminalPhase.Offline, "The terminal needs a connection.", "Connect")

    @Test
    fun theEndOffersToAttachAgain() =
        assertStatus(TerminalPhase.Ended, "The terminal was detached or has ended.", "Attach again")

    @Test
    fun aSessionOfAnotherWindowSaysWhatToDo() = assertStatus(
        TerminalPhase.Refused(TerminalProblem.HeldElsewhere),
        "Another window on the computer has this session open. Close it there first.",
        "Try again",
    )

    @Test
    fun aSessionThatIsNotRunningSaysSo() = assertStatus(
        TerminalPhase.Refused(TerminalProblem.NotRunning),
        "This session is not running, so there is nothing to attach to.",
        "Start it",
    )

    @Test
    fun aStartSaysSo() = assertStatus(TerminalPhase.Starting, "Starting the session\u2026", null)

    @Test
    fun aStartThatFailedIsTriedAgain() = assertStatus(
        TerminalPhase.Refused(TerminalProblem.NotStarted),
        "The computer could not start this session. Try again, or open it on the computer.",
        "Try again",
    )

    /** What was drawn stays on the screen in every state. */
    private fun assertStatus(phase: TerminalPhase, text: String, action: String?) {
        show(live.copy(phase = phase))
        compose.onNodeWithText(text).assertIsDisplayed()
        compose.onNodeWithText(SCREEN).assertIsDisplayed()
        action?.let { compose.onNodeWithText(it).performClick() }
        assertEquals(listOfNotNull(action?.let { "again" }), done)
    }

    private fun isCaptureBlocked() =
        compose.activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0

    @Test
    fun thePasswordFieldHidesTheTextAndBlocksCaptureOnlyWhileItIsThere() {
        var asked by mutableStateOf<PasswordPrompt?>(null)
        compose.setContent {
            val ui = live.copy(passwordPrompt = asked)
            TerminalScreen(ui, session, actions, password, width = WidthClass.Compact) { BasicText(SCREEN, it) }
        }
        assertFalse(compose.runOnIdle(::isCaptureBlocked))
        asked = PasswordPrompt(1, 1)
        compose.onNodeWithText("Hidden while you type, sent to the program only, not saved.").assertIsDisplayed()
        assertTrue(compose.runOnIdle(::isCaptureBlocked))
        compose.onNodeWithContentDescription("Password").performTextInput("canary")
        compose.onNodeWithText("canary", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Send").performClick()
        tap("Type in the terminal instead")
        assertEquals(listOf("password 1 canary", "close 1"), done)
        asked = null
        assertFalse(compose.runOnIdle(::isCaptureBlocked))
    }

    @Test
    fun thePasswordFieldRefusesControlCharacters() {
        val pasted = listOf("ca", "\r\n", "n", "\t\u001B", "a", "\u007F\u009B", "ry", "\n").joinToString("")
        show(live.copy(passwordPrompt = PasswordPrompt(1, 1)))
        compose.onNodeWithContentDescription("Password").performTextInput(pasted)
        assertEquals(emptyList(), done)
        compose.onNodeWithText("Send").performClick()
        assertEquals(listOf("password 1 canary"), done)
    }

    @Test
    fun theNextPromptGetsAnEmptyField() {
        var asked by mutableStateOf(PasswordPrompt(1, 1))
        compose.setContent {
            val ui = live.copy(passwordPrompt = asked)
            TerminalScreen(ui, session, actions, password, width = WidthClass.Compact) { BasicText(SCREEN, it) }
        }
        compose.onNodeWithContentDescription("Password").performTextInput("canary")
        asked = PasswordPrompt(1, 2)
        assertTrue(compose.runOnIdle(::isCaptureBlocked))
        compose.onNodeWithContentDescription("Password").assertIsFocused().performTextInput("b")
        compose.onNodeWithText("Send").performClick()
        assertEquals(listOf("password 2 b"), done)
    }

    @Test
    fun aCopyShowsTheWholeTextWithItsHiddenCharacters() {
        val question = TerminalQuestion.CopyText("rm\u202E x")
        compose.setContent { TerminalQuestionDialog(question, { done += "yes" }, { done += "no" }) }
        compose.onNodeWithText("""rm\u202E x""").assertIsDisplayed()
        compose.onNodeWithText("Copy").performClick()
        assertEquals(listOf("yes"), done)
    }

    @Test
    fun aLinkShowsItsTarget() {
        val question = TerminalQuestion.OpenLink("https://a.example/x")
        compose.setContent { TerminalQuestionDialog(question, { done += "yes" }, { done += "no" }) }
        compose.onNodeWithText("https://a.example/x").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(listOf("no"), done)
    }
}
