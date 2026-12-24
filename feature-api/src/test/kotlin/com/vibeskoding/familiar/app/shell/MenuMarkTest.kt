package com.vibeskoding.familiar.app.shell

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vibeskoding.familiar.ui.system.component.FamiliarMenu
import com.vibeskoding.familiar.ui.system.component.MenuEntry
import com.vibeskoding.familiar.ui.system.icons.UiAction
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals

/** A menu opens with no row marked; the focus edge shows only to a person who uses a keyboard (G-27). */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h640dp-mdpi")
class MenuMarkTest {
    @get:Rule
    val compose = createComposeRule()

    private fun openMenu(isTouch: Boolean) {
        InstrumentationRegistry.getInstrumentation().setInTouchMode(isTouch)
        compose.setContent {
            FamiliarTheme {
                FamiliarMenu(
                    listOf(MenuEntry(UiAction.Rename, FIRST, {}), MenuEntry(UiAction.Copy, SECOND, {})),
                    onDismiss = {},
                )
            }
        }
    }

    /** A pixel at the start edge of a row, where only its fill and its focus edge are drawn. */
    private fun edgeOf(row: String): Int {
        val image = compose.onNodeWithText(row).captureToImage().asAndroidBitmap()
        return image.getPixel(0, image.height / 2)
    }

    @Test
    fun openedByTouchNoRowIsFocusedOrDrawnDifferently() {
        openMenu(isTouch = true)

        compose.onAllNodes(isFocusable() and isFocused()).assertCountEquals(0)
        assertEquals(edgeOf(SECOND), edgeOf(FIRST))
    }

    @Test
    fun openedByAKeyboardTheFirstRowHasTheFocus() {
        openMenu(isTouch = false)

        compose.onNodeWithText(FIRST).assertIsFocused()
    }

    private companion object {
        const val FIRST = "Rename"
        const val SECOND = "Copy name"
    }
}
