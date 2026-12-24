package com.vibeskoding.familiar.app.ui.computers

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.ui.system.component.Banner
import com.vibeskoding.familiar.ui.system.component.BannerTone
import com.vibeskoding.familiar.ui.system.component.NoticeAction
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

/** US-056: the explanation before Android asks, and the line that can be hidden; compact and expanded. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class NotifyNoticesTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()

    private fun show(content: @Composable () -> Unit) = compose.setContent { FamiliarTheme { content() } }

    private fun explanation() = show { NotifyExplanation({ events += "continue" }, { events += "later" }) }

    @Test
    fun theExplanationSaysWhyAndLeavesTheChoice() {
        explanation()
        compose.onNodeWithText("Know when a session needs you").assertIsDisplayed()
        compose.onNodeWithText("Continue").assertIsDisplayed().performClick()
        compose.onNodeWithText("Not now").assertIsDisplayed().performClick()
        assertEquals(listOf("continue", "later"), events)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1280dp-h800dp")
    fun theExplanationFitsAWideWindow() {
        explanation()
        compose.onNodeWithText("Continue").assertIsDisplayed()
        compose.onNodeWithText("Not now").assertIsDisplayed()
    }

    @Test
    fun theLineLeadsToTheSettingsAndCanBeHidden() {
        val turnOn = NoticeAction("Turn on") { events += "settings" }
        show { HideableLine(Banner(BannerTone.Warning, "Notifications are off", turnOn)) { events += "hide" } }
        compose.onNodeWithText("Notifications are off").assertIsDisplayed()
        compose.onNodeWithText("Turn on").performClick()
        compose.onNodeWithContentDescription("Hide").performClick()
        assertEquals(listOf("settings", "hide"), events)
    }
}
