package com.vibeskoding.familiar.app.ui.computers

import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.computers.R
import com.vibeskoding.familiar.ui.system.component.Banner
import com.vibeskoding.familiar.ui.system.component.BannerTone
import com.vibeskoding.familiar.ui.system.component.NoticeAction
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The line that says that notifications are off is one whole sentence on a small phone, in both languages: none of it
 * is left out by an ellipsis. Native graphics measure the real font.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp")
class NotifyOffLineTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()

    private fun text(id: Int): String = ApplicationProvider.getApplicationContext<Context>().getString(id)

    private fun layoutOf(shown: String): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(shown)
            .assertIsDisplayed()
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { read -> check(read(layouts)) }
        return layouts.single()
    }

    private fun assertWholeOnOneLine() {
        compose.setContent {
            FamiliarTheme { NotifyOffLine(onTurnOn = { events += "settings" }, onHide = { events += "hide" }) }
        }
        val layout = layoutOf(text(R.string.computers_notify_off))
        assertEquals(1, layout.lineCount)
        assertFalse(layout.isLineEllipsized(0), "cut: ${layout.layoutInput.text}")
        compose.onNodeWithText(text(R.string.computers_notify_settings)).assertIsDisplayed().performClick()
        compose.onNodeWithContentDescription(text(R.string.computers_put_away))
            .performClick()
        assertEquals(listOf("settings", "hide"), events)
    }

    /** The measure above can fail: the sentence this line had before does not fit. */
    @Test
    fun aLongSentenceIsCutAt360() {
        val long = "Notifications are off: you will not see when a session needs you."
        compose.setContent {
            FamiliarTheme {
                HideableLine(Banner(BannerTone.Warning, long, NoticeAction("Turn on") {})) {}
            }
        }
        assertTrue(layoutOf(long).isLineEllipsized(0))
    }

    @Test
    fun englishFitsAt360() = assertWholeOnOneLine()

    @Test
    @Config(sdk = [36], qualifiers = "w300dp-h640dp")
    fun englishFitsAt300() = assertWholeOnOneLine()

    @Test
    @Config(sdk = [36], qualifiers = "in-w360dp-h800dp")
    fun indonesianFitsAt360() = assertWholeOnOneLine()

    @Test
    @Config(sdk = [36], qualifiers = "in-w300dp-h640dp")
    fun indonesianFitsAt300() = assertWholeOnOneLine()
}
