package com.vibeskoding.familiar.app.shell

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.KeyInjectionScope
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertLeftPositionInRootIsEqualTo
import androidx.compose.ui.test.assertTopPositionInRootIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.withKeysDown
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.feature.AppSlot
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.app.feature.Navigator
import com.vibeskoding.familiar.app.feature.stacked
import com.vibeskoding.familiar.core.design.Dp
import com.vibeskoding.familiar.core.layout.Fold
import com.vibeskoding.familiar.core.layout.FoldAxis
import com.vibeskoding.familiar.core.layout.Span
import com.vibeskoding.familiar.core.layout.WindowShape
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** The shell with one stand-in feature: each place shows its name, a counter that must survive, and its links. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w1280dp-h800dp-mdpi")
class ShellTest {
    @get:Rule
    val compose = createComposeRule()

    private val session = SessionRef(1L, assertNotNull(SessionId.parse("s-1").getOrNull()))
    private val chat = Destination.Chat(session)
    private val files = Destination.Files(session)
    private val model = ShellModel(SavedStateHandle())
    private var width by mutableIntStateOf(1280)
    private var fold: Fold? by mutableStateOf(null)

    private var isChatDocked = false
    private var isOpen by mutableStateOf(true)
    private val screen = object : LifecycleOwner {
        override val lifecycle = LifecycleRegistry(this)
    }
    private val reports = mutableListOf<List<Destination>>()

    private val everything = object : Feature {
        override fun owns(destination: Destination) = true

        override fun hasDock(destination: Destination) = destination is Destination.Chat && isChatDocked

        @Composable
        override fun Content(destination: Destination, navigator: Navigator, modifier: Modifier) {
            val name = destination::class.simpleName.orEmpty()
            var count by rememberSaveable { mutableIntStateOf(0) }
            Column(modifier.testTag(name)) {
                BasicText("$name count $count", Modifier.clickable { count++ })
                BasicText("$name to list", Modifier.clickable { navigator.open(Destination.Sessions) })
                BasicText("$name to files", Modifier.clickable { navigator.open(files) })
                BasicText("$name keys", Modifier.focusable())
                BasicText("$name to chat", Modifier.clickable { navigator.open(chat) })
            }
        }
    }

    private fun show(at: Int) {
        width = at
        compose.runOnIdle { screen.lifecycle.currentState = Lifecycle.State.RESUMED }
        compose.setContent {
            val window = WindowShape(Dp.of(width), Dp.of(700), fold)
            CompositionLocalProvider(LocalLifecycleOwner provides screen) {
                FamiliarTheme { if (isOpen) Shell(model, listOf(everything), notices, reports::add, window) }
            }
        }
    }

    private var isNoticeShown by mutableStateOf(false)
    private val notices = AppSlot { navigator, modifier ->
        if (isNoticeShown) {
            BasicText("Update ready", modifier.clickable { navigator.open(Destination.Settings) })
        }
    }

    @Test
    fun aNoticeStandsAboveThePanesAndCanOpenAPlace() {
        show(at = 360)
        compose.onNodeWithText("Update ready").assertDoesNotExist()
        isNoticeShown = true
        tap("Update ready")
        compose.onNodeWithTag("Settings").assertIsDisplayed()
    }

    @Test
    fun aNoticeTakesItsOwnRoomSoThatNoPaneLiesUnderIt() {
        show(at = 360)
        compose.onNodeWithTag("Sessions").assertTopPositionInRootIsEqualTo(0.dp)
        isNoticeShown = true
        val notice = compose.onNodeWithText("Update ready").getUnclippedBoundsInRoot()
        compose.onNodeWithTag("Sessions").assertTopPositionInRootIsEqualTo(notice.bottom)
        isNoticeShown = false
        compose.onNodeWithTag("Sessions").assertTopPositionInRootIsEqualTo(0.dp)
    }

    @Test
    fun twoNoticesStandOneUnderTheOther() {
        var isFirstShown by mutableStateOf(true)
        val first = AppSlot { _, modifier -> if (isFirstShown) BasicText("Connection ended", modifier.height(40.dp)) }
        val both = stacked(first, AppSlot { _, modifier -> BasicText("Update ready", modifier) })
        compose.setContent { FamiliarTheme { Shell(model, listOf(everything), both, onPlaces = {}) } }
        compose.onNodeWithText("Connection ended").assertTopPositionInRootIsEqualTo(0.dp)
        compose.onNodeWithText("Update ready").assertTopPositionInRootIsEqualTo(40.dp)
        isFirstShown = false
        compose.onNodeWithText("Update ready").assertTopPositionInRootIsEqualTo(0.dp)
    }

    private fun tap(text: String) = compose.onNodeWithText(text).performClick()

    @Test
    fun aNarrowWindowShowsTheChatInPlaceOfTheListAndTheListAsADrawer() {
        show(at = 360)
        tap("Sessions to chat")
        compose.onNodeWithTag("Sessions").assertDoesNotExist()
        tap("Chat to list")
        compose.onNodeWithTag("Sessions").assertIsDisplayed().assertWidthIsEqualTo(306.dp)
        tap("Sessions to chat")
        compose.onNodeWithTag("Sessions").assertDoesNotExist()
        compose.onNodeWithTag("Chat").assertIsDisplayed()
    }

    @Test
    fun aWideWindowShowsTheListTheChatAndTheFilesSideBySide() {
        show(at = 1280)
        compose.onNodeWithText("Choose a session from the list.").assertIsDisplayed()
        tap("Sessions to chat")
        tap("Chat to files")
        compose.onNodeWithTag("Sessions").assertWidthIsEqualTo(320.dp)
        compose.onNodeWithTag("Chat").assertLeftPositionInRootIsEqualTo(320.dp).assertWidthIsEqualTo(480.dp)
        compose.onNodeWithTag("Files").assertLeftPositionInRootIsEqualTo(800.dp).assertWidthIsEqualTo(480.dp)
        tap("Chat to files")
        compose.onNodeWithTag("Files").assertDoesNotExist()
        tap("Chat to list")
        compose.onNodeWithTag("Sessions").assertWidthIsEqualTo(64.dp)
    }

    @Test
    fun whatAPaneHoldsSurvivesAResizeAndATripToAnotherPlace() {
        show(at = 1280)
        tap("Sessions to chat")
        tap("Chat count 0")
        width = 360
        compose.onNodeWithText("Chat count 1").assertIsDisplayed()
        tap("Chat to files")
        compose.onNodeWithTag("Chat").assertDoesNotExist()
        width = 1280
        compose.onNodeWithText("Chat count 1").assertIsDisplayed()
        compose.onNodeWithTag("Files").assertIsDisplayed()
    }

    @Test
    fun aPlaceThatWasLeftStartsAgain() {
        show(at = 1280)
        tap("Sessions to chat")
        tap("Chat count 0")
        compose.runOnIdle { model.move { it.back() } }
        tap("Sessions to chat")
        compose.onNodeWithText("Chat count 0").assertIsDisplayed()
    }

    @Test
    fun theSecondPaneAppearsAt840() {
        show(at = 839)
        tap("Sessions to chat")
        compose.onNodeWithTag("Sessions").assertDoesNotExist()
        width = 840
        compose.onNodeWithTag("Sessions").assertIsDisplayed()
        compose.onNodeWithTag("Chat").assertIsDisplayed()
    }

    @Test
    fun theShellReportsThePlacesItsPanesDraw() {
        show(at = 1280)
        tap("Sessions to chat")
        tap("Chat to files")
        assertReported(
            listOf(Destination.Sessions),
            listOf(Destination.Sessions, chat),
            listOf(Destination.Sessions, chat, files),
        )
        width = 360
        assertReported(listOf(files))
    }

    @Test
    fun theShellReportsNothingWhileItIsNotOnTheScreen() {
        show(at = 360)
        tap("Sessions to chat")
        assertReported(listOf(Destination.Sessions), listOf(chat))
        compose.runOnIdle { screen.lifecycle.currentState = Lifecycle.State.CREATED }
        assertReported(emptyList())
        compose.runOnIdle { screen.lifecycle.currentState = Lifecycle.State.RESUMED }
        assertReported(listOf(chat))
        isOpen = false
        assertReported(emptyList())
    }

    /** What was reported since the last look. */
    private fun assertReported(vararg places: List<Destination>) {
        compose.runOnIdle { assertEquals(places.toList(), reports.toList()) }
        reports.clear()
    }

    @Test
    fun nothingIsDrawnAcrossAFold() {
        show(at = 1200)
        tap("Sessions to chat")
        fold = Fold(FoldAxis.Vertical, Span(Dp.of(590), Dp.of(610)))
        compose.onNodeWithTag("Sessions").assertWidthIsEqualTo(590.dp)
        compose.onNodeWithTag("Chat").assertLeftPositionInRootIsEqualTo(610.dp).assertWidthIsEqualTo(590.dp)
        fold = Fold(FoldAxis.Horizontal, Span(Dp.of(340), Dp.of(360)))
        compose.onNodeWithTag("Chat").assertHeightIsEqualTo(340.dp)
        compose.onNodeWithTag("Sessions").assertHeightIsEqualTo(340.dp)
    }

    @Test
    fun aPlaceWithADockGetsBothHalvesOnATableAndTheOthersOnlyTheUpperOne() {
        isChatDocked = true
        fold = Fold(FoldAxis.Horizontal, Span(Dp.of(340), Dp.of(360)))
        show(at = 1280)
        tap("Sessions to chat")
        tap("Chat to files")
        compose.onNodeWithTag("Chat").assertHeightIsEqualTo(700.dp)
        compose.onNodeWithTag("Files").assertHeightIsEqualTo(340.dp)
        compose.onNodeWithTag("Sessions").assertHeightIsEqualTo(340.dp)
    }

    @Test
    @OptIn(ExperimentalTestApi::class)
    fun shortcutsOpenAndCloseTheFilesAndEscapeClosesOnlyThem() {
        show(at = 1280)
        compose.runOnIdle { model.move { it.open(chat) } }
        compose.onNodeWithText("Chat keys").requestFocus()
        fun press(keys: KeyInjectionScope.() -> Unit) = compose.onNodeWithText("Chat keys").performKeyInput(keys)
        press { withKeysDown(listOf(Key.CtrlLeft, Key.ShiftLeft)) { pressKey(Key.E) } }
        compose.onNodeWithTag("Files").assertIsDisplayed()
        repeat(2) { press { pressKey(Key.Escape) } }
        compose.onNodeWithTag("Files").assertDoesNotExist()
        compose.onNodeWithTag("Chat").assertIsDisplayed()
        press { withKeysDown(listOf(Key.CtrlLeft)) { pressKey(Key.B) } }
        compose.onNodeWithTag("Sessions").assertWidthIsEqualTo(64.dp)
    }
}
