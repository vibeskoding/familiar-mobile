package com.vibeskoding.familiar.app.shell

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.ui.system.component.RowAction
import com.vibeskoding.familiar.ui.system.component.SwipeReveal
import com.vibeskoding.familiar.ui.system.icons.UiAction
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

/** The buttons behind a row (US-142.1). */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp")
class SwipeRevealTest {
    @get:Rule
    val compose = createComposeRule()

    private val done = mutableListOf<String>()

    private fun showRow(
        direction: LayoutDirection = LayoutDirection.Ltr,
        actions: List<RowAction> = listOf(
            RowAction(UiAction.Stop, STOP) { done += "stop" },
            RowAction(UiAction.Delete, DELETE) { done += "delete" },
        ),
    ) = compose.setContent {
        CompositionLocalProvider(LocalLayoutDirection provides direction) {
            FamiliarTheme {
                SwipeReveal(actions, Modifier.testTag(ROW)) {
                    Box(Modifier.fillMaxWidth().height(60.dp).clickable { done += "open" })
                }
            }
        }
    }

    private fun buttons(name: String) = compose.onNodeWithContentDescription(name)

    @Test
    fun aClosedRowShowsNoButton() {
        showRow()

        buttons(STOP).assertDoesNotExist()
        buttons(DELETE).assertDoesNotExist()
    }

    @Test
    fun aFullSwipeShowsTheButtonsAndRunsNothing() {
        showRow()

        compose.onNodeWithTag(ROW).performTouchInput { swipeLeft() }

        buttons(STOP).assertExists()
        buttons(DELETE).assertExists()
        assertEquals(emptyList<String>(), done)
    }

    @Test
    fun aShownButtonRunsItsActionAndClosesTheRow() {
        showRow()
        compose.onNodeWithTag(ROW).performTouchInput { swipeLeft() }

        buttons(DELETE).performClick()

        assertEquals(listOf("delete"), done)
        buttons(DELETE).assertDoesNotExist()
    }

    @Test
    fun aSwipeBackClosesTheRow() {
        showRow()
        compose.onNodeWithTag(ROW).performTouchInput { swipeLeft() }

        compose.onNodeWithTag(ROW).performTouchInput { swipeRight() }

        buttons(STOP).assertDoesNotExist()
    }

    @Test
    fun fromRightToLeftTheSwipeGoesTheOtherWay() {
        showRow(LayoutDirection.Rtl)

        compose.onNodeWithTag(ROW).performTouchInput { swipeLeft() }
        buttons(STOP).assertDoesNotExist()
        compose.onNodeWithTag(ROW).performTouchInput { swipeRight() }

        buttons(STOP).assertExists()
    }

    @Test
    fun aRestingPointerShowsTheButtonsAndLeavingHidesThem() {
        showRow()

        compose.onNodeWithTag(ROW).performMouseInput { enter(center) }
        buttons(STOP).assertExists()
        compose.onNodeWithTag(ROW).performMouseInput { exit() }

        buttons(STOP).assertDoesNotExist()
    }

    @Test
    fun aRowWithoutActionsDoesNotMove() {
        showRow(actions = emptyList())

        compose.onNodeWithTag(ROW).performTouchInput { swipeLeft() }

        buttons(STOP).assertDoesNotExist()
    }

    private companion object {
        const val ROW = "row"
        const val STOP = "Stop"
        const val DELETE = "Delete"
    }
}
