package com.vibeskoding.familiar.app.ui.files

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextRange
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.presentation.files.EditBlock
import com.vibeskoding.familiar.app.presentation.files.EditorEvent
import com.vibeskoding.familiar.app.presentation.files.EditorNotice
import com.vibeskoding.familiar.app.presentation.files.EditorPhase
import com.vibeskoding.familiar.app.presentation.files.EditorQuestion
import com.vibeskoding.familiar.app.presentation.files.EditorState
import com.vibeskoding.familiar.app.presentation.files.SaveProblem
import com.vibeskoding.familiar.core.document.unifiedDiff
import com.vibeskoding.familiar.core.files.FolderProblem
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

private const val KIB = 1024L

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp")
class EditorScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val field = TextFieldState("alpha beta alpha", TextRange.Zero)
    private val ready = EditorState(EditorPhase.Ready(field))
    private val events = mutableListOf<EditorEvent>()
    private var closed = 0
    private var state by mutableStateOf(ready)

    private fun show(shown: EditorState) {
        state = shown
        compose.setContent {
            FamiliarTheme { EditorScreen("a.txt", state, { events += it }, { closed++ }) }
        }
    }

    private fun savesOnlyAChange() {
        show(ready)
        compose.onNodeWithText("Save").assertIsNotEnabled()
        state = ready.copy(changed = true)
        compose.onNodeWithText("Unsaved changes").assertIsDisplayed()
        compose.onNodeWithText("Save").performClick()
        assertEquals(listOf<EditorEvent>(EditorEvent.Save), events)
    }

    @Test
    fun saveOnAPhone() = savesOnlyAChange()

    @Test
    @Config(qualifiers = "w1280dp-h800dp")
    fun saveOnATablet() = savesOnlyAChange()

    @Test
    fun typingUndoRedoAndKeysChangeTheText() {
        show(ready)
        compose.onNodeWithText("Undo").assertIsNotEnabled()
        compose.onNodeWithText("Tab").performClick()
        compose.onNodeWithTag(EDITOR_TAG).performTextInput("x")
        compose.runOnIdle { assertEquals("\txalpha beta alpha", field.text.toString()) }
        compose.onNodeWithText("Undo").assertIsEnabled().performClick()
        compose.onNodeWithText("Redo").assertIsEnabled()
    }

    @Test
    fun findGoesFromMatchToMatch() {
        show(ready)
        compose.onNodeWithText("Find").performClick()
        compose.onNodeWithContentDescription("Find").performTextInput("ALPHA")
        compose.onNodeWithText("Next").performClick()
        compose.runOnIdle { assertEquals(TextRange(0, 5), field.selection) }
        compose.onNodeWithText("Next").performClick()
        compose.runOnIdle { assertEquals(TextRange(11, 16), field.selection) }
        compose.onNodeWithContentDescription("Find").performTextInput("!")
        compose.onNodeWithText("Next").performClick()
        compose.onNodeWithText("Not in this file").assertIsDisplayed()
    }

    @Test
    fun aReadOnlyFileSaysWhy() {
        show(EditorState(EditorPhase.Blocked(EditBlock.TooLarge(512 * KIB))))
        compose.onNodeWithText("Too large to edit here: 512 KiB; limit 256 KiB").assertIsDisplayed()
        state = EditorState(EditorPhase.Blocked(EditBlock.NotWritable))
        compose.onNodeWithText("may not write", substring = true).assertIsDisplayed()
        state = EditorState(EditorPhase.Problem(FolderProblem.NotConnected))
        compose.onNodeWithText("Try again").performClick()
        assertEquals(listOf<EditorEvent>(EditorEvent.Retry), events)
    }

    @Test
    fun leavingOffersThreeWays() {
        show(ready.copy(changed = true, question = EditorQuestion.Leave))
        listOf("Discard", "Keep editing").forEach { compose.onNodeWithText(it).performClick() }
        assertEquals(listOf(EditorEvent.Discard, EditorEvent.Dismiss), events)
    }

    @Test
    fun aConflictShowsTheDifferenceAndFourWays() {
        val difference = unifiedDiff("theirs", "mine", "a.txt", "a.txt")
        show(ready.copy(question = EditorQuestion.Conflict(difference)))
        compose.onNodeWithText("Show differences").performClick()
        compose.onNodeWithText("+mine", substring = true).assertIsDisplayed()
        listOf("Reload, lose my changes", "Overwrite", "Save as copy").forEach {
            compose.onNodeWithText(it).performClick()
        }
        assertEquals(listOf(EditorEvent.Reload, EditorEvent.Overwrite, EditorEvent.SaveBeside), events)
    }

    @Test
    fun aFailedSaveOffersACopy() {
        show(ready.copy(notice = EditorNotice.NotSaved(SaveProblem.NoSpace)))
        compose.onNodeWithText("Save as copy").performClick()
        assertEquals(listOf<EditorEvent>(EditorEvent.SaveBeside), events)
    }

    @Test
    fun theScreenClosesWhenTheEditorIsDone() {
        show(ready.copy(closed = true))
        compose.runOnIdle { assertEquals(1, closed) }
    }
}
