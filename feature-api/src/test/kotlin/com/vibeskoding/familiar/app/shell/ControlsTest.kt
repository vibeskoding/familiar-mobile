package com.vibeskoding.familiar.app.shell

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vibeskoding.familiar.core.design.Dp
import com.vibeskoding.familiar.core.layout.Fold
import com.vibeskoding.familiar.core.layout.FoldAxis
import com.vibeskoding.familiar.core.layout.Span
import com.vibeskoding.familiar.ui.system.component.Banner
import com.vibeskoding.familiar.ui.system.component.BannerSlot
import com.vibeskoding.familiar.ui.system.component.BannerTone
import com.vibeskoding.familiar.ui.system.component.CheckRow
import com.vibeskoding.familiar.ui.system.component.ConfirmDialog
import com.vibeskoding.familiar.ui.system.component.ConfirmTexts
import com.vibeskoding.familiar.ui.system.component.ContentSheet
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.IconToggle
import com.vibeskoding.familiar.ui.system.component.LocalFold
import com.vibeskoding.familiar.ui.system.component.MenuEntry
import com.vibeskoding.familiar.ui.system.component.MessageHost
import com.vibeskoding.familiar.ui.system.component.Messages
import com.vibeskoding.familiar.ui.system.component.MoreActions
import com.vibeskoding.familiar.ui.system.component.PickerItem
import com.vibeskoding.familiar.ui.system.component.PickerSheet
import com.vibeskoding.familiar.ui.system.component.RowTexts
import com.vibeskoding.familiar.ui.system.component.Segment
import com.vibeskoding.familiar.ui.system.component.SegmentedRow
import com.vibeskoding.familiar.ui.system.component.SwitchRow
import com.vibeskoding.familiar.ui.system.icons.UiAction
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The controls of `ui-system`; they are tested here because this module runs Compose tests on the JVM. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w800dp-h800dp-mdpi")
class ControlsTest {
    @get:Rule
    val compose = createComposeRule()

    private val done = mutableListOf<String>()

    /** With a keyboard, as opposed to touch, a button takes the focus. */
    @Before
    fun useAKeyboard() = InstrumentationRegistry.getInstrumentation().setInTouchMode(false)

    private fun show(content: @Composable () -> Unit) = compose.setContent { FamiliarTheme(content = content) }

    @Test
    fun aMenuRunsTheRowAndClosesAndADisabledRowDoesNothing() {
        show {
            MoreActions(
                listOf(
                    MenuEntry(UiAction.Rename, "Rename", { done += "rename" }),
                    MenuEntry(UiAction.Delete, "Delete", { done += "delete" }, enabled = false),
                ),
            )
        }
        compose.onNodeWithContentDescription("More actions").performClick()
        compose.onNodeWithText("Delete").assertIsNotEnabled()
        compose.onNodeWithText("Rename").performClick()
        compose.onNodeWithText("Rename").assertDoesNotExist()
        assertEquals(listOf("rename"), done)
    }

    @Test
    fun aMenuWithoutRowsHasNoButton() {
        show { MoreActions(emptyList()) }
        compose.onNodeWithContentDescription("More actions").assertDoesNotExist()
    }

    @Test
    fun aQuestionStartsOnCancelAndEscapeCancels() {
        show {
            val texts = ConfirmTexts("Delete file?", "It cannot be undone.", "Delete file")
            ConfirmDialog(texts, onConfirm = { done += "confirm" }, onCancel = { done += "cancel" })
        }
        compose.onNodeWithText("Cancel").assertIsFocused().performKeyInput { pressKey(Key.Escape) }
        assertEquals(listOf("cancel"), done)
        compose.onNodeWithText("Delete file").performClick()
        assertEquals(listOf("cancel", "confirm"), done)
    }

    @Test
    fun aSheetStaysAfterTheHingeOfAFoldedWindow() {
        var fold by mutableStateOf(Fold(FoldAxis.Vertical, Span(Dp.of(390), Dp.of(410))))
        show {
            CompositionLocalProvider(LocalFold provides fold) {
                ContentSheet("Details", onDismiss = {}) { FamiliarText("Body") }
            }
        }
        assertTrue(compose.onNodeWithText("Body").getUnclippedBoundsInRoot().left >= 410.dp)
        fold = Fold(FoldAxis.Horizontal, Span(Dp.of(390), Dp.of(410)))
        assertTrue(compose.onNodeWithText("Details").getUnclippedBoundsInRoot().top >= 410.dp)
    }

    @Test
    fun aPickerFiltersAndGivesBackTheKey() {
        val items = listOf(PickerItem("a", "Alpha"), PickerItem("b", "Beta", "second"), PickerItem("b", "Again"))
        show { PickerSheet("Pick", items, onPick = { done += it }, onDismiss = {}, selected = "a") }
        compose.onNodeWithText("Again").assertDoesNotExist()
        compose.onNodeWithContentDescription("Selected").assertExists()
        compose.onNode(hasSetTextAction()).performTextInput("SECOND")
        compose.onNodeWithText("Alpha").assertDoesNotExist()
        compose.onNodeWithText("Beta").performClick()
        assertEquals(listOf("b"), done)
        compose.onNode(hasSetTextAction()).performTextInput("x")
        compose.onNodeWithText("Nothing matches.").assertIsDisplayed()
    }

    @Test
    fun theMostSeriousBannerIsShownAndTheOthersAreCounted() {
        val banners = listOf(Banner(BannerTone.Info, "Old list"), Banner(BannerTone.Error, "Offline"))
        show { BannerSlot(banners) }
        compose.onNodeWithText("Offline").assertIsDisplayed()
        compose.onNodeWithText("Old list").assertDoesNotExist()
        compose.onNodeWithContentDescription("1 more notice").performClick()
        compose.onNodeWithText("Old list").assertIsDisplayed()
    }

    @Test
    fun messagesFollowOneAnotherAndTheSameTextIsNotRepeated() {
        val messages = Messages()
        repeat(2) { messages.show("Copied") }
        messages.show("Archived")
        compose.mainClock.autoAdvance = false
        show { MessageHost(messages) }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("Copied").assertExists()
        compose.mainClock.advanceTimeBy(4_100)
        compose.onNodeWithText("Archived").assertExists()
        compose.mainClock.advanceTimeBy(4_100)
        compose.onNodeWithText("Archived").assertDoesNotExist()
    }

    @Test
    fun rowsAndTogglesSayTheirState() {
        var isOn by mutableStateOf(false)
        show {
            Column {
                SwitchRow(RowTexts("Sound"), isOn, onChange = { isOn = it })
                CheckRow(RowTexts("Agree"), isOn, onChange = {}, enabled = false)
                IconToggle(UiAction.OpenTerminal, "Terminal", isOn, onClick = { isOn = !isOn })
                SegmentedRow(listOf(Segment("a", "One"), Segment("b", "Two")), "b", onSelect = { done += it })
            }
        }
        compose.onNodeWithText("Sound").assertIsOff().performClick().assertIsOn()
        compose.onNodeWithText("Agree").assertIsOn().assertIsNotEnabled()
        compose.onNodeWithContentDescription("Terminal").assertIsOn().performClick().assertIsOff()
        compose.onNodeWithText("Two").assertIsSelected()
        compose.onNodeWithText("One").performClick()
        assertEquals(listOf("a"), done)
    }
}
