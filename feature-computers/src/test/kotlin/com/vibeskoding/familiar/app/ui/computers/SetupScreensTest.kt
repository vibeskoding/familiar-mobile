package com.vibeskoding.familiar.app.ui.computers

import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.presentation.computers.SaveResult
import com.vibeskoding.familiar.core.computer.ComputerForm
import com.vibeskoding.familiar.core.computer.SetupStep
import com.vibeskoding.familiar.core.computer.place
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

private const val WIDE = "w1280dp-h800dp"

/** US-010: the frame, the first and the last step, on a small phone (360 x 640) and in a wide window. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp")
class SetupScreensTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()

    private fun show(content: @Composable () -> Unit) = compose.setContent { FamiliarTheme { content() } }

    @Composable
    private fun frame(step: SetupStep, back: (() -> Unit)? = null, content: @Composable (Modifier) -> Unit) =
        SetupFrame(step, step.place(hasApprovals = false), back, content)

    private fun hello() = show { frame(SetupStep.Hello) { SetupHello({ events += "start" }, it) } }

    private fun done(notStored: Boolean = false) = show {
        frame(SetupStep.Done(1)) { SetupDone("Desk", notStored, { events += "finish" }, it) }
    }

    private fun checkHello() {
        hello()
        compose.onNodeWithContentDescription("Step 1 of 6").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").assertDoesNotExist()
        compose.onAllNodesWithText("About 5 minutes").assertCountEquals(0)
        compose.onNodeWithText("Why?").performClick()
        compose.onNodeWithText("About 5 minutes").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Add computer").assertIsDisplayed().performClick()
        assertEquals(listOf("start"), events)
    }

    @Test
    fun helloSaysWhatIsNeededAndHidesTheDetails() = checkHello()

    @Test
    @Config(sdk = [36], qualifiers = WIDE)
    fun helloFitsAWideWindow() = checkHello()

    @Test
    fun theLastStepSaysWhatIsReadyAndWhatGitHubSees() {
        done()
        compose.onNodeWithText("Connected to Desk").assertIsDisplayed()
        compose.onNodeWithText("Familiar checks GitHub once a day for updates; GitHub sees your IP and app version.")
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Go to my sessions").assertIsDisplayed().performClick()
        assertEquals(listOf("finish"), events)
    }

    @Test
    fun aStepWithAWayBackHasIt() {
        val back: () -> Unit = { events += "back" }
        val form = AddComputerActions(save = { SaveResult.LabelTaken }, saved = {}, cancel = back)
        show {
            val start = FormStart(ComputerForm(host = "desk.lan"))
            frame(SetupStep.AddComputer, back) { AddComputerScreen(form, it, start) }
        }
        compose.onNodeWithContentDescription("Step 2 of 6").assertIsDisplayed()
        compose.onNodeWithText("desk.lan").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        assertEquals(listOf("back"), events)
    }

    @Test
    fun theGuideSpeaksOneLineForTheStep() {
        hello()
        compose.onNodeWithText("Hi! I will help you reach your computer from here.").assertIsDisplayed()
    }

    @Test
    fun theLastStepCelebratesOnce() {
        compose.mainClock.autoAdvance = false
        done()
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithTag(CELEBRATION_TAG).assertExists()
        compose.mainClock.advanceTimeBy(CELEBRATION_OVER_MILLIS)
        compose.onNodeWithTag(CELEBRATION_TAG).assertDoesNotExist()
    }

    @Test
    fun underReducedMotionNothingCelebrates() {
        val resolver = ApplicationProvider.getApplicationContext<Context>().contentResolver
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        compose.mainClock.autoAdvance = false
        done()
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithTag(CELEBRATION_TAG).assertDoesNotExist()
    }

    @Test
    fun noStepBeforeTheLastOneCelebrates() {
        compose.mainClock.autoAdvance = false
        show { frame(SetupStep.Identity(1)) {} }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithTag(CELEBRATION_TAG).assertDoesNotExist()
    }

    @Test
    fun aCompletedStepShowsACheckButASecurityQuestionDoesNot() {
        var step by mutableStateOf<SetupStep>(SetupStep.AddComputer)
        show { frame(step) {} }
        compose.onNodeWithTag(STEP_DONE_TAG, useUnmergedTree = true).assertDoesNotExist()
        step = SetupStep.Identity(1)
        compose.onNodeWithTag(STEP_DONE_TAG, useUnmergedTree = true).assertDoesNotExist()
        step = SetupStep.Key(1)
        compose.onNodeWithTag(STEP_DONE_TAG, useUnmergedTree = true).assertExists()
    }

    @Test
    fun theApprovalsStepHasThePageAndTheWayOn() {
        val step = SetupStep.Approvals(1)
        show {
            SetupFrame(step, step.place(hasApprovals = true), onBack = null) { modifier ->
                SetupApprovals({ events += "on" }, modifier) { FamiliarText("page of the cards", it) }
            }
        }
        compose.onNodeWithContentDescription("Step 6 of 7").assertIsDisplayed()
        compose.onNodeWithText("page of the cards").assertIsDisplayed()
        compose.onNodeWithText("Continue").assertIsDisplayed().performClick()
        assertEquals(listOf("on"), events)
    }
}

/** Longer than the particles fly. */
private const val CELEBRATION_OVER_MILLIS = 3_000L
