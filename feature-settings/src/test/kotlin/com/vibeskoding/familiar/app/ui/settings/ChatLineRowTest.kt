package com.vibeskoding.familiar.app.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertRangeInfoEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.presentation.settings.SettingsRow
import com.vibeskoding.familiar.app.presentation.settings.SliderItem
import com.vibeskoding.familiar.app.ui.update.UpdateActions
import com.vibeskoding.familiar.core.settings.ChatLineHeight
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val NAME = "Chat line height"

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w360dp-h700dp")
class ChatLineRowTest {
    @get:Rule
    val compose = createComposeRule()

    private var stored by mutableStateOf("")
    private val chosen = mutableListOf<String>()
    private val actions = SettingsActions(
        moves = SettingsMoves({}, {}, {}, {}),
        switch = { _, _ -> },
        choose = { _, _ -> },
        slide = { _, value ->
            chosen += value
            stored = value
        },
        clear = {},
        updates = UpdateActions({}, {}, {}, {}, {}),
    )

    private fun show(width: Int) = compose.setContent {
        val size = DpSize(width.dp, 700.dp)
        DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(size)) {
            FamiliarTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    SettingsRowView(SettingsRow.Slider(SliderItem.ChatLine, stored), actions) {}
                }
            }
        }
    }

    private fun slider() = compose.onNodeWithContentDescription(NAME)

    private fun everyValueIsUnderAFinger(width: Int) {
        show(width)
        val bounds = slider().getUnclippedBoundsInRoot()
        assertTrue(bounds.left >= 0.dp && bounds.right <= width.dp, "the track leaves the window: $bounds")
        val last = ChatLineHeight.keys.lastIndex
        ChatLineHeight.keys.indices.reversed().forEach { step ->
            slider().performTouchInput { click(Offset(step * (this.width - 1f) / last, centerY)) }
            compose.waitForIdle()
        }
        assertEquals(ChatLineHeight.keys.reversed().filterNot { it == "1.5" && chosen.isEmpty() }, chosen)
    }

    @Test
    fun everyValueIsReachableOnAPhone() = everyValueIsUnderAFinger(360)

    @Test
    fun everyValueIsReachableOnTheNarrowestWindow() = everyValueIsUnderAFinger(300)

    @Test
    fun theValueFollowsTheDensityUntilItIsMovedAndCanFollowAgain() {
        show(360)
        compose.onNodeWithText("Follows density").assertExists()
        compose.onNodeWithText("Reset").assertDoesNotExist()
        slider().assertRangeInfoEquals(ProgressBarRangeInfo(3f, 0f..6f, 5))
        slider().performSemanticsAction(SemanticsActions.SetProgress) { set -> assertTrue(set(6f)) }
        compose.onNodeWithText("1.8").assertExists()
        compose.onNodeWithText("Reset").performClick()
        compose.onNodeWithText("Follows density").assertExists()
        assertEquals(listOf("1.8", ""), chosen)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun theArrowKeysStepThroughTheValuesAndStopAtTheEnds() {
        stored = "1.7"
        show(360)
        slider().requestFocus()
        // One call each, so the slider shows the value of a press before the next one, as between two real presses.
        listOf(Key.DirectionRight, Key.DirectionRight, Key.DirectionLeft).forEach { arrow ->
            slider().performKeyInput { pressKey(arrow) }
        }
        assertEquals(listOf("1.8", "1.7"), chosen)
    }

    @Test
    @Config(qualifiers = "+in")
    fun indonesianWritesTheFactorWithAComma() {
        stored = "1.2"
        show(360)
        compose.onNodeWithText("1,2").assertExists()
    }
}
