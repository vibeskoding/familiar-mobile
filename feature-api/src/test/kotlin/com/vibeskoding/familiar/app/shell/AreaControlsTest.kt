package com.vibeskoding.familiar.app.shell

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.testing.assertEveryLookHolds
import com.vibeskoding.familiar.ui.system.component.AreaChip
import com.vibeskoding.familiar.ui.system.component.FieldTexts
import com.vibeskoding.familiar.ui.system.component.LabelledArea
import com.vibeskoding.familiar.ui.system.component.ReadingArea
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val PREVIEW = "ssh to [host] failed for [user] on the [host] again"
private const val MANY_LINES = 40

/** The fields of several lines of `ui-system`. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h700dp")
class AreaControlsTest {
    @get:Rule
    val compose = createComposeRule()

    private val chips = listOf(
        AreaChip(7, 13, "a hidden host"),
        AreaChip(25, 31, "a hidden user name"),
    )

    private fun show(content: @Composable () -> Unit) = compose.setContent { FamiliarTheme(content = content) }

    private fun height() = compose.onNode(hasSetTextAction()).getUnclippedBoundsInRoot().height

    @Test
    fun anAreaKeepsEveryLineAndGrowsWithThem() {
        val state = TextFieldState()
        show {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                LabelledArea(state, FieldTexts("What happened?", hint = "Optional"))
            }
        }
        val empty = height()
        val note = (1..MANY_LINES).joinToString("\n") { "line $it" }
        compose.onNode(hasSetTextAction()).performTextInput(note)
        assertEquals(note, state.text.toString())
        // A fifth of the lines is already far more than the three of an empty field, in every density.
        assertTrue(height() > empty * (MANY_LINES / 8))
    }

    @Test
    fun aReadingAreaTellsTheSelectionAndCannotBeTypedInto() {
        val state = TextFieldState(PREVIEW)
        show { ReadingArea(state, FieldTexts("Preview"), chips) }
        val field = compose.onNodeWithContentDescription("Preview:", substring = true)
        field.assert(SemanticsMatcher.keyNotDefined(SemanticsActions.InsertTextAtCursor))
        field.performTextInputSelection(TextRange(0, 3))
        assertEquals(TextRange(0, 3), state.selection)
    }

    @Test
    fun aReaderHearsWordsForTheChips() {
        show { ReadingArea(TextFieldState(PREVIEW), FieldTexts("Preview"), chips) }
        compose.onNode(
            hasContentDescription("Preview: ssh to a hidden host failed for a hidden user name on the [host] again"),
        ).assertExists()
    }

    @Test
    fun aChipPastTheEndOfTheTextIsLeftOut() {
        show { ReadingArea(TextFieldState("short"), FieldTexts("Preview"), chips) }
        compose.onNode(hasContentDescription("Preview: short")).assertExists()
    }

    @Test
    fun bothHoldInEveryLook() = compose.assertEveryLookHolds {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            LabelledArea(TextFieldState(PREVIEW), FieldTexts("What happened?", problem = "This cannot be saved."))
            ReadingArea(TextFieldState(PREVIEW.repeat(4)), FieldTexts("Preview"), chips)
        }
    }
}
