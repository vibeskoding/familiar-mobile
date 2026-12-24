package com.vibeskoding.familiar.app.shell

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.KeyInjectionScope
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.test.withKeysDown
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.feature.AppShortcut
import com.vibeskoding.familiar.app.feature.OnShortcut
import com.vibeskoding.familiar.app.feature.Shortcuts
import com.vibeskoding.familiar.app.feature.keepsKeysForTheProgram
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class ShortcutsTest {
    @get:Rule
    val compose = createComposeRule()

    private val done = mutableListOf<String>()
    private var isInnerShown by mutableStateOf(true)

    private fun show() = compose.setContent {
        ShortcutScope(Shortcuts()) {
            OnShortcut(AppShortcut.Terminal) { done += "outer" }
            OnShortcut(AppShortcut.Files) { done += "files" }
            OnShortcut(AppShortcut.Save, enabled = false) { done += "save" }
            if (isInnerShown) OnShortcut(AppShortcut.Terminal) { done += "inner" }
            Column {
                Box(Modifier.size(10.dp).testTag("plain").focusable())
                Box(Modifier.size(10.dp).testTag("terminal").keepsKeysForTheProgram().focusable())
            }
        }
    }

    private fun press(tag: String, keys: KeyInjectionScope.() -> Unit) {
        compose.onNodeWithTag(tag).requestFocus()
        compose.onNodeWithTag(tag).performKeyInput(keys)
        compose.waitForIdle()
    }

    @Test
    fun theNewestActionOnTheScreenAnswers() {
        show()
        press("plain") { withKeyDown(Key.CtrlLeft) { pressKey(Key.Grave) } }
        isInnerShown = false
        press("plain") { withKeyDown(Key.CtrlLeft) { pressKey(Key.Grave) } }
        assertEquals(listOf("inner", "outer"), done)
    }

    @Test
    fun onlyWhatDoesSomethingHereIsBound() {
        val shortcuts = Shortcuts()
        compose.setContent {
            ShortcutScope(shortcuts) {
                OnShortcut(AppShortcut.Save, enabled = false) { }
                if (isInnerShown) OnShortcut(AppShortcut.Files) { }
            }
        }
        assertEquals(listOf(AppShortcut.Files), compose.runOnIdle { shortcuts.bound })
        isInnerShown = false
        assertEquals(emptyList(), compose.runOnIdle { shortcuts.bound })
    }

    @Test
    fun aKeyThatIsNoShortcutHereIsLeftAlone() {
        show()
        press("plain") {
            pressKey(Key.Grave)
            withKeyDown(Key.CtrlLeft) { pressKey(Key.S) }
            withKeyDown(Key.CtrlLeft) { pressKey(Key.E) }
            withKeysDown(listOf(Key.CtrlLeft, Key.AltLeft)) { pressKey(Key.Grave) }
        }
        assertEquals(emptyList(), done)
    }

    @Test
    fun aFocusedTerminalLeavesOnlyCtrlShiftToTheApp() {
        show()
        press("terminal") {
            withKeyDown(Key.CtrlLeft) { pressKey(Key.Grave) }
            pressKey(Key.Escape)
        }
        assertEquals(emptyList(), done)
        press("terminal") {
            withKeysDown(listOf(Key.CtrlLeft, Key.ShiftLeft)) {
                pressKey(Key.E)
                pressKey(Key.Grave)
            }
        }
        assertEquals(listOf("files", "inner"), done)
    }

    @Test
    fun noShortcutAnswersACardAndNoTwoShareAKey() {
        val names = AppShortcut.entries.map { it.name.lowercase() }
        val answers = listOf("allow", "approve", "deny", "answer")
        assertEquals(emptyList(), names.filter { name -> answers.any { it in name } })
        assertEquals(AppShortcut.entries.size, AppShortcut.entries.map { it.key }.toSet().size)
    }

    @Test
    fun theSheetListsWhatIsBoundAndTheNote() {
        val bound = listOf(AppShortcut.Files, AppShortcut.Sidebar)
        compose.setContent { FamiliarTheme { ShortcutSheet(bound, onDismiss = {}) } }
        compose.onNodeWithText("Keyboard shortcuts").assertIsDisplayed()
        compose.onNodeWithText("Ctrl+Shift+E").assertExists()
        compose.onNodeWithText("Ctrl+S").assertDoesNotExist()
        compose.onNodeWithText("No shortcut ever approves a card.").assertExists()
    }
}
