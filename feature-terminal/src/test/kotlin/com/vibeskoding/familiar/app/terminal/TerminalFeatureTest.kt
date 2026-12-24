package com.vibeskoding.familiar.app.terminal

import android.app.Application
import android.content.Context
import android.os.Looper
import android.view.KeyEvent.ACTION_DOWN
import android.view.KeyEvent.ACTION_UP
import android.view.KeyEvent.KEYCODE_C
import android.view.KeyEvent.KEYCODE_CTRL_LEFT
import android.view.KeyEvent.KEYCODE_EQUALS
import android.view.KeyEvent.KEYCODE_ESCAPE
import android.view.KeyEvent.KEYCODE_F
import android.view.KeyEvent.KEYCODE_MINUS
import android.view.KeyEvent.KEYCODE_X
import android.view.KeyEvent.META_CTRL_ON
import android.view.KeyEvent.META_SHIFT_ON
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.adapter.terminal.keepsForApp
import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.LocalShortcuts
import com.vibeskoding.familiar.app.feature.Navigator
import com.vibeskoding.familiar.app.feature.Platform
import com.vibeskoding.familiar.app.feature.Shortcuts
import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.report.ProblemRecorder
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.terminal.TerminalShortcut
import com.vibeskoding.familiar.host.approval.ApprovalDesk
import com.vibeskoding.familiar.host.composer.PromptDesk
import com.vibeskoding.familiar.host.computer.ComputerRepository
import com.vibeskoding.familiar.host.data.PhoneState
import com.vibeskoding.familiar.host.data.SettingsStore
import com.vibeskoding.familiar.host.fake.FakeComputers
import com.vibeskoding.familiar.host.fake.FakeConnections
import com.vibeskoding.familiar.host.fake.FakeSessionDirectory
import com.vibeskoding.familiar.host.fake.InMemorySettings
import com.vibeskoding.familiar.host.records.PhoneRecords
import com.vibeskoding.familiar.host.security.AppLocker
import com.vibeskoding.familiar.host.security.PersonCheck
import com.vibeskoding.familiar.host.terminal.SessionTerminal
import com.vibeskoding.familiar.host.terminal.TerminalPlace
import com.vibeskoding.familiar.host.time.WallClock
import com.vibeskoding.familiar.host.transcript.SessionActivityFeed
import com.vibeskoding.familiar.host.update.AppUpdates
import com.vibeskoding.familiar.ui.system.component.LocalMessages
import com.vibeskoding.familiar.ui.system.component.MessageHost
import com.vibeskoding.familiar.ui.system.component.Messages
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class TerminalFeatureTest {
    @get:Rule
    val compose = createComposeRule()

    private val session = SessionRef(1, assertNotNull(SessionId.parse("s-1").getOrNull()))
    private val terminal = FakeTerminal()
    private val row = SessionRow(name = "Fix the build", cwd = "/home/me/kite\u202E")
    private val opener = FakeOpener(Outcome.Success(terminal))
    private val went = mutableListOf<Any>()
    private val navigator = object : Navigator {
        override fun open(destination: Destination) {
            went += destination
        }

        override fun back() {
            went += "back"
        }
    }
    private val studio = Computer(1, "Studio", SshAddress("studio", 22, "me"))
    private lateinit var display: ScreenDisplay
    private val feature = TerminalFeature(Services(), { opener }) { events ->
        ScreenDisplay(events).also { display = it }
    }

    /** What the shell gives a place: its state lives until the place leaves the stack. */
    private val place = object : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }
    private val shortcuts = Shortcuts()
    private val messages = Messages()
    private var isDrawn by mutableStateOf(true)

    private fun show(destination: Destination) = compose.setContent {
        CompositionLocalProvider(
            LocalViewModelStoreOwner provides place,
            LocalShortcuts provides shortcuts,
            LocalMessages provides messages,
        ) {
            if (isDrawn) feature.Content(destination, navigator, Modifier)
            MessageHost(messages)
        }
    }

    @Test
    fun theTerminalOfTheSessionIsShownAndTyped() {
        show(Destination.Terminal(session))
        terminal.prints("$ make")
        compose.waitUntil { display.text.value == "$ make" }
        compose.onNodeWithText("$ make").assertIsDisplayed()
        compose.onNodeWithText("Fix the build").assertIsDisplayed()
        assertEquals(TerminalPlace.Session(session), opener.opened.single().first)
        compose.waitUntil { compose.onAllNodesWithText("Attaching", substring = true).fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithContentDescription("Escape").performClick()
        compose.waitUntil { terminal.typed == listOf("<Escape>") }
        compose.onNodeWithContentDescription("Terminal").performClick()
        assertEquals(listOf<Any>(Destination.Chat(session)), went)
    }

    @Test
    fun aScreenOnTopKeepsItAndLeavingFreesIt() {
        show(Destination.Terminal(session))
        terminal.prints("kept")
        compose.waitUntil { display.text.value == "kept" }
        isDrawn = false
        compose.waitForIdle()
        assertEquals(0, terminal.closes)
        isDrawn = true
        compose.onNodeWithText("kept").assertIsDisplayed()
        assertEquals(1, opener.opened.size)

        isDrawn = false
        compose.runOnIdle { place.viewModelStore.clear() }
        compose.waitUntil {
            shadowOf(Looper.getMainLooper()).idle()
            display.isClosed
        }
        assertEquals(1, terminal.closes)
    }

    @Test
    fun theAgentViewIsTheProgramsOwnListOfOneComputer() {
        show(Destination.AgentTerminal(1))
        compose.onNodeWithText("Agents on Studio").assertIsDisplayed()
        compose.onNodeWithContentDescription("Terminal").assertDoesNotExist()
        compose.waitUntil { opener.opened.isNotEmpty() }
        assertEquals(TerminalPlace.AgentView(1), opener.opened.single().first)
    }

    @Test
    fun aShortcutChangesTheTextOfEveryTerminal() {
        show(Destination.Terminal(session))
        val before = compose.runOnIdle { assertNotNull(display.lastLook).textSize.value }
        compose.runOnIdle { assertTrue(shortcuts.handle(ctrl(KEYCODE_EQUALS))) }
        compose.runOnIdle { assertTrue(assertNotNull(display.lastLook).textSize.value > before) }
        compose.runOnIdle { assertTrue(shortcuts.handle(ctrl(KEYCODE_MINUS))) }
        compose.runOnIdle { assertEquals(before, assertNotNull(display.lastLook).textSize.value) }
    }

    private fun ctrl(code: Int) = KeyEvent(android.view.KeyEvent(0L, 0L, ACTION_DOWN, code, 0, META_CTRL_ON))

    @Test
    fun thePasswordFieldGivesTheFocusBack() {
        show(Destination.Terminal(session))
        terminal.prints("Password: ")
        compose.waitUntil { compose.onAllNodesWithText("Send").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(0, display.focused)
        compose.onNodeWithContentDescription("Password").performTextInput("canary")
        compose.onNodeWithText("Send").performClick()
        compose.waitUntil { terminal.typed == listOf("canary\r") }
        compose.onNodeWithText("Send").assertDoesNotExist()
        compose.runOnIdle { assertEquals(1, display.focused) }
    }

    @Test
    fun aLinkNoAppOpensSaysSo() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>()).checkActivities(true)
        show(Destination.Terminal(session))
        terminal.prints("x")
        compose.waitUntil { display.text.value == "x" }
        compose.runOnIdle { assertNotNull(display.lastEvents).onLink("https://a.example/x") }
        compose.onNodeWithText("Open").performClick()
        compose.onNodeWithText("No app on this phone opens links.").assertIsDisplayed()
    }

    private fun askedForTrust() {
        show(Destination.Terminal(session))
        terminal.prints("TRUST? (y/n)")
        compose.waitUntil { compose.onAllNodesWithText("Open terminal").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun aYesToTheFolderLeadsToTheChat() {
        askedForTrust()
        compose.onNodeWithText("""/home/me/kite\u202E""", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Open terminal").performClick()
        compose.onNodeWithText("Open terminal").assertDoesNotExist()
        assertEquals(emptyList(), went)
        terminal.prints("\u001B[2J\u001B[HREADY")
        compose.waitUntil { went.isNotEmpty() }
        compose.onNodeWithText("Folder trusted").assertIsDisplayed()
        assertEquals(listOf<Any>(Destination.Chat(session)), went)
        assertEquals(emptyList(), terminal.typed)
    }

    @Test
    fun aNoToTheFolderLeadsBack() {
        askedForTrust()
        compose.onNodeWithText("Open terminal").performClick()
        terminal.isOver = true
        terminal.ends()
        compose.waitUntil { went.isNotEmpty() }
        compose.onNodeWithText("Nothing started").assertIsDisplayed()
        assertEquals(listOf<Any>("back"), went)
    }

    private fun showFolder() {
        show(Destination.FolderTerminal(1, "/home/me/kite\u202E"))
        compose.waitUntil { opener.opened.isNotEmpty() }
        assertEquals(TerminalPlace.Folder(1, "/home/me/kite\u202E"), opener.opened.single().first)
        compose.onNodeWithText("""kite\u202E""").assertIsDisplayed()
        compose.onNodeWithContentDescription("Terminal").assertDoesNotExist()
        terminal.prints("TRUST? (y/n)")
        compose.waitUntil { compose.onAllNodesWithText("Open terminal").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("""/home/me/kite\u202E""", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Open terminal").performClick()
        assertEquals(emptyList(), went)
    }

    @Test
    fun aYesInTheTerminalOfAFolderLeadsBackToTheStart() {
        showFolder()
        terminal.prints("\u001B[2J\u001B[HREADY")
        compose.waitUntil { went.isNotEmpty() }
        compose.onNodeWithText("Folder trusted").assertIsDisplayed()
        assertEquals(listOf<Any>("back"), went)
        assertEquals(emptyList(), terminal.typed)
    }

    @Test
    fun aNoInTheTerminalOfAFolderStartsNothing() {
        showFolder()
        terminal.isOver = true
        terminal.ends()
        compose.waitUntil { went.isNotEmpty() }
        compose.onNodeWithText("Nothing started").assertIsDisplayed()
        assertEquals(listOf<Any>("back"), went)
        assertEquals(emptyList(), terminal.typed)
    }

    @Test
    fun aYesInTheAgentViewStaysThere() {
        show(Destination.AgentTerminal(1))
        terminal.prints("TRUST? (y/n)")
        compose.waitUntil { compose.onAllNodesWithText("Open terminal").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Open terminal").performClick()
        terminal.prints("\u001B[2J\u001B[HREADY")
        compose.waitUntil { compose.onAllNodesWithText("Folder trusted").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(emptyList(), went)
    }

    @Test
    fun cancelLeavesTheQuestionOpenOnTheComputer() {
        askedForTrust()
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(listOf<Any>("back"), went)
        assertEquals(emptyList(), terminal.typed)
    }

    @Test
    fun onlyCtrlShiftIsKeptFromTheProgram() {
        val shortcuts = mutableListOf<TerminalShortcut>()
        fun isKept(code: Int, meta: Int = 0, action: Int = ACTION_DOWN) =
            keepsForApp(KeyEvent(android.view.KeyEvent(0L, 0L, action, code, 0, meta)), shortcuts::add)

        assertEquals(false, isKept(KEYCODE_ESCAPE))
        assertEquals(false, isKept(KEYCODE_F, META_CTRL_ON))
        assertEquals(false, isKept(KEYCODE_C, META_CTRL_ON))
        assertEquals(false, isKept(KEYCODE_CTRL_LEFT, META_CTRL_ON or META_SHIFT_ON))
        assertEquals(emptyList(), shortcuts)
        assertEquals(true, isKept(KEYCODE_X, META_CTRL_ON or META_SHIFT_ON))
        assertEquals(true, isKept(KEYCODE_C, META_CTRL_ON or META_SHIFT_ON))
        assertEquals(true, isKept(KEYCODE_C, META_CTRL_ON or META_SHIFT_ON, ACTION_UP))
        assertEquals(listOf(TerminalShortcut.Copy), shortcuts)
    }

    private inner class Services : AppServices {
        override val platform: Platform = object : Platform {
            override val context: Context get() = ApplicationProvider.getApplicationContext()
            override val scope = CoroutineScope(SupervisorJob() + TestDispatchers().background)
            override val clock: WallClock get() = unused()
            override val phoneState: PhoneState get() = unused()
            override val settings: SettingsStore = InMemorySettings()
            override val computers: ComputerRepository = FakeComputers(studio)
            override val records: PhoneRecords get() = unused()
        }
        override val connections = FakeConnections()
        override val sessions =
            FakeSessionDirectory(listOf(SessionEntry(session, "pc", row)))
        override val activity: SessionActivityFeed get() = unused()
        override val terminal: SessionTerminal get() = unused()
        override val prompts: PromptDesk get() = unused()
        override val approvals: ApprovalDesk get() = unused()
        override val personCheck: PersonCheck get() = unused()
        override val appLocker: AppLocker get() = unused()
        override val problems: ProblemRecorder get() = unused()
        override val updates: AppUpdates? get() = unused()
    }

    private fun unused(): Nothing = error("the terminal view does not use it")
}
