package com.vibeskoding.familiar.app.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.ui.system.component.IconAction
import com.vibeskoding.familiar.ui.system.component.onRightClick
import com.vibeskoding.familiar.ui.system.icons.UiAction
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** Mouse and trackpad (US-132), with injected mouse events. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w800dp-h800dp-mdpi")
class PointerTest {
    @get:Rule
    val compose = createComposeRule()

    private val done = mutableListOf<String>()

    private fun showRow() = compose.setContent {
        FamiliarTheme {
            Box(
                Modifier.size(40.dp).testTag("row").background(Color.White)
                    .onRightClick { done += "menu" }
                    .clickable { done += "open" },
            )
        }
    }

    private fun colourOfRow(): Int {
        val image = compose.onNodeWithTag("row").captureToImage().asAndroidBitmap()
        return image.getPixel(image.width / 2, image.height / 2)
    }

    @Test
    fun aRowThatCanBeClickedShowsTheMouseOverIt() {
        showRow()
        val plain = colourOfRow()
        compose.onNodeWithTag("row").performMouseInput { enter(center) }
        val hovered = colourOfRow()
        assertNotEquals(plain, hovered)
        compose.onNodeWithTag("row").performMouseInput { press() }
        assertNotEquals(hovered, colourOfRow())
        compose.onNodeWithTag("row").performMouseInput {
            release()
            exit()
        }
        assertEquals(plain, colourOfRow())
    }

    @Test
    fun aRightClickOpensTheMenuAndNeverTheRow() {
        showRow()
        compose.onNodeWithTag("row").performMouseInput { rightClick() }
        assertEquals(listOf("menu"), done)
        compose.onNodeWithTag("row").performMouseInput { click() }
        compose.onNodeWithTag("row").performClick()
        assertEquals(listOf("menu", "open", "open"), done)
    }

    @Test
    fun anIconButtonTellsItsNameOnceTheMouseRestsOnIt() {
        compose.setContent { FamiliarTheme { IconAction(UiAction.Refresh, "Refresh", { done += "refresh" }) } }
        val button = compose.onNodeWithContentDescription("Refresh")
        fun tooltips() = compose.onAllNodes(isPopup()).fetchSemanticsNodes().size
        compose.mainClock.autoAdvance = false
        button.performMouseInput { enter(center) }
        compose.mainClock.advanceTimeBy(400)
        assertEquals(0, tooltips())
        compose.mainClock.advanceTimeBy(200)
        assertEquals(1, tooltips())
        button.performMouseInput { click() }
        compose.mainClock.advanceTimeBy(1_000)
        assertEquals(0, tooltips())
        assertEquals(listOf("refresh"), done)
    }
}
