package com.vibeskoding.familiar.app.shell

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.testing.assertEveryLookHolds
import com.vibeskoding.familiar.ui.system.component.ActionRow
import com.vibeskoding.familiar.ui.system.component.AppBar
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.CheckRow
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.IconAction
import com.vibeskoding.familiar.ui.system.component.MenuEntry
import com.vibeskoding.familiar.ui.system.component.RowTexts
import com.vibeskoding.familiar.ui.system.component.SectionHeader
import com.vibeskoding.familiar.ui.system.component.SwitchRow
import com.vibeskoding.familiar.ui.system.icons.UiAction
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertContains
import kotlin.test.assertFailsWith

/** The harness for every screen finds what it promises, and the controls and pages of this module hold. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1280dp-h800dp-mdpi")
class ScreenLooksTest {
    @get:Rule
    val compose = createComposeRule()

    private val sentence = "Your computers, their trusted fingerprints and the approval history."

    private fun problemsOf(content: @Composable () -> Unit): String =
        assertFailsWith<AssertionError> { compose.assertEveryLookHolds(content = content) }.message.orEmpty()

    @Test
    fun aTextThatIsCutOnlyWithLargeLettersIsFound() {
        val found = problemsOf { FamiliarText("Two words", Modifier.height(24.dp)) }
        assertContains(found, "LargestText at 320 dp: the text \"Two words\" is cut")
        assert("Plain" !in found) { found }
    }

    @Test
    fun aTextThatLeavesTheWindowIsFound() {
        assertContains(problemsOf { BasicText("Far", Modifier.offset(x = 310.dp)) }, "\"Far\" leaves the window")
    }

    @Test
    fun aControlWithoutANameIsFound() {
        assertContains(problemsOf { Box(Modifier.size(48.dp).clickable { }) }, "a control without a name")
    }

    @Test
    fun aTextThatOnlyEndsInAnEllipsisForLackOfHeightIsFound() {
        val found = problemsOf { BasicText(sentence, Modifier.height(24.dp), overflow = TextOverflow.Ellipsis) }
        assertContains(found, "Plain at 320 dp: the text \"$sentence\" is cut")
    }

    @Test
    fun anEllipsisAndAScrollingListAreNoProblem() = compose.assertEveryLookHolds {
        Column(Modifier.height(100.dp).verticalScroll(rememberScrollState())) {
            BasicText(sentence, maxLines = 1, overflow = TextOverflow.Ellipsis)
            repeat(20) { BasicText(sentence) }
        }
    }

    @Test
    fun theControlsHoldInEveryLook() = compose.assertEveryLookHolds {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            val more = listOf(MenuEntry(UiAction.Rename, "Rename", {}))
            AppBar("A title that is longer than its bar", subtitle = sentence, onBack = {}, more = more) {
                IconAction(UiAction.Refresh, "Refresh", {})
            }
            SectionHeader("Security")
            ActionRow(RowTexts("Approval history", sentence), onClick = {})
            SwitchRow(RowTexts("App lock", sentence), checked = true, onChange = {})
            CheckRow(RowTexts("Studio"), checked = false, onChange = {})
            FamiliarButton("Trust and connect", {}, weight = ButtonWeight.Primary)
            FamiliarButton("Delete all data", {}, weight = ButtonWeight.Danger)
        }
    }

    @Test
    fun thePageAboutNewerDataHoldsInEveryLook() {
        val newer = object : LocalData {
            override suspend fun isFromNewerVersion() = true

            override suspend fun deleteAll() = false
        }
        compose.assertEveryLookHolds { LocalDataGate(newer, startAgain = {}) {} }
    }
}
