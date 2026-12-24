package com.vibeskoding.familiar.app.ui.projects

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.presentation.projects.FolderProblem
import com.vibeskoding.familiar.app.presentation.projects.FolderRow
import com.vibeskoding.familiar.app.presentation.projects.FolderRowKind
import com.vibeskoding.familiar.app.presentation.projects.FolderUi
import com.vibeskoding.familiar.app.presentation.projects.NewSessionUi
import com.vibeskoding.familiar.app.presentation.projects.StartProblem
import com.vibeskoding.familiar.app.presentation.projects.StartStage
import com.vibeskoding.familiar.core.project.KnownProject
import com.vibeskoding.familiar.core.project.ProjectRef
import com.vibeskoding.familiar.core.project.ProjectSessions
import com.vibeskoding.familiar.core.project.stepsOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w360dp-h740dp")
class NewSessionScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val name = TextFieldState()
    private val did = mutableListOf<String>()
    private val project = ProjectRef(1, "/w/app 😀")
    private val labels = mapOf(1L to "desk", 2L to "lab")
    private val ready = NewSessionUi(emptyList(), project, labels)
    private val actions = NewSessionActions(
        onProject = { did += "project" },
        onStart = { did += "start" },
        onCancel = { did += "cancel" },
        onBack = { did += "back" },
    )
    private val folderActions = FolderActions(
        onType = { did += "type $it" },
        onSubmit = { _, _ -> did += "submit" },
        onOpen = { did += "open $it" },
        onToggleHidden = { did += "hidden" },
        onUse = { did += "use $it" },
        onBack = { did += "back" },
    )

    private fun show(ui: NewSessionUi, prompt: String = "do it") =
        compose.setContent { NewSessionScreen(ui, NewSessionFields(TextFieldState(prompt), name), "agent", actions) }

    @Test
    fun aPromptAndAProjectAreEnoughToStart() {
        show(ready, prompt = "")
        compose.onNodeWithText("Start").assertIsNotEnabled()
        compose.onNodeWithText("What should it work on?").assertExists()
        compose.onNodeWithContentDescription("Prompt").performTextInput("fix it")
        compose.onNodeWithText("Named after its first answer").performTextInput("-n 😀")
        assertEquals("-n 😀", name.text.toString())
        compose.onNodeWithText("Start").assertIsEnabled().performClick()
        compose.onNodeWithText("Project: app 😀 · desk").performClick()
        assertEquals(listOf("start", "project"), did)
    }

    @Test
    fun withoutAProjectNothingStarts() {
        show(ready.copy(target = null))
        compose.onNodeWithText("Choose a project").assertIsDisplayed()
        compose.onNodeWithText("Start").assertIsNotEnabled()
    }

    @Test
    fun aHeldPromptCanBeTakenBack() {
        show(ready.copy(start = StartStage.Waiting))
        compose.onNodeWithText("Waiting for the connection", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Start").assertIsNotEnabled()
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(listOf("cancel"), did)
    }

    @Test
    fun aStartOnItsWayCannotBeCancelled() {
        show(ready.copy(start = StartStage.Starting))
        compose.onNodeWithText("Starting…").assertIsDisplayed()
        compose.onNodeWithText("Cancel").assertDoesNotExist()
    }

    @Test
    fun aRefusalShowsTheWordsOfTheCommandAndTheNextStep() {
        show(ready.copy(start = StartStage.Failed(StartProblem.Refused("not trusted"))))
        compose.onNodeWithText("The computer did not start it: not trusted", substring = true).assertIsDisplayed()
        compose.onNodeWithText("open agent in it once", substring = true).assertExists()
        compose.onNodeWithText("Start").assertIsEnabled()
    }

    @Test
    fun anUntrustedFolderSaysWhatToDoOnTheComputerAndKeepsThePrompt() {
        show(ready.copy(start = StartStage.Failed(StartProblem.NotTrusted(project))))
        compose.onNodeWithText("Nobody has trusted the folder app 😀", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Open agent in it once", substring = true).assertExists()
        compose.onNodeWithText("do it").assertExists()
        compose.onNodeWithText("Start").assertIsEnabled()
    }

    @Test
    fun thePickerOffersProjectsAndAFolderOfEveryComputer() {
        val known = KnownProject(project, ProjectSessions(project.folder, 2, 1), pickedAt = null, isCurrent = true)
        compose.setContent {
            ProjectPicker(ready.copy(projects = listOf(known)), { did += "$it" }, { did += "browse $it" }, {})
        }
        compose.onNodeWithText("desk · /w/app 😀 · 2 sessions").performClick()
        compose.onNodeWithText("Browse lab…").performClick()
        assertEquals(listOf("$project", "browse 2"), did)
    }

    private val rows = listOf(
        FolderRow("/w/a", "a", FolderRowKind.Folder),
        FolderRow("/w/closed", "closed", FolderRowKind.Locked),
        FolderRow("/w/f.txt", "f.txt", FolderRowKind.File),
    )

    private fun show(ui: FolderUi) = compose.setContent { FolderScreen(ui, "desk", folderActions) }

    @Test
    fun onlyAFolderThatCanBeReadOpens() {
        show(FolderUi("/w", stepsOf("/w"), rows))
        did.clear()
        compose.onNodeWithText("closed").assertIsNotEnabled()
        compose.onNodeWithText("No permission to read").assertExists()
        compose.onNodeWithText("f.txt").assertIsNotEnabled()
        compose.onNodeWithText("a").performClick()
        compose.onNodeWithText("/").performClick()
        compose.onNodeWithText("Use this folder").performClick()
        assertEquals(listOf("open /w/a", "open /", "use /w"), did)
    }

    @Test
    fun anEmptyFolderCanStillBeUsed() {
        show(FolderUi("/w", stepsOf("/w"), emptyList()))
        compose.onNodeWithText("No subfolders").assertIsDisplayed()
        compose.onNodeWithText("Use this folder").assertIsEnabled()
    }

    @Test
    fun aFilterThatFindsNothingNamesItself() {
        show(FolderUi("/w", stepsOf("/w"), emptyList(), query = "xyz"))
        compose.onNodeWithText("No folder matches “xyz”").assertIsDisplayed()
    }

    @Test
    fun aProblemIsShownAndNothingCanBeUsedWithoutAFolder() {
        show(FolderUi(problem = FolderProblem.NotAFolder))
        compose.onNodeWithText("This is a file, not a folder").assertIsDisplayed()
        compose.onNodeWithText("Use this folder").assertIsNotEnabled()
    }

    @Test
    fun aFolderThatLoadsSaysSo() {
        show(FolderUi("/w", stepsOf("/w")))
        compose.onNodeWithText("Reading the folder…").assertIsDisplayed()
    }
}
