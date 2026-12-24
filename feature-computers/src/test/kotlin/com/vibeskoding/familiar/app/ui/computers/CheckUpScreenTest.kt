package com.vibeskoding.familiar.app.ui.computers

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.presentation.computers.CheckUpUi
import com.vibeskoding.familiar.core.computer.BackgroundReason
import com.vibeskoding.familiar.core.computer.CardsFinding
import com.vibeskoding.familiar.core.computer.CheckFindings
import com.vibeskoding.familiar.core.computer.CliFindings
import com.vibeskoding.familiar.core.computer.CommandFinding
import com.vibeskoding.familiar.core.computer.PermissionFinding
import com.vibeskoding.familiar.core.computer.Reach
import com.vibeskoding.familiar.core.computer.SessionsFinding
import com.vibeskoding.familiar.core.computer.VersionedFeature
import com.vibeskoding.familiar.core.computer.checkRows
import com.vibeskoding.familiar.core.computer.isFinished
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

private const val WIDE = "w1280dp-h800dp"

private val COMPUTER = CliFindings(
    shell = "/bin/bash",
    command = CommandFinding.Found("/usr/bin/claude", onPlainPath = true),
    versionText = "2.1.357",
    permission = PermissionFinding("default", allowsEveryCommand = false),
)

private val ALL_WELL = CheckFindings(Reach.Online, COMPUTER, sessions = SessionsFinding.Works)

/** US-011 and US-012: every state of the check-up, on a small phone and in a wide window. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp")
class CheckUpScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()

    private fun show(content: @Composable () -> Unit) = compose.setContent { FamiliarTheme { content() } }

    private fun step(findings: CheckFindings?) = show {
        val ui = findings?.let { checkRows(it).let { rows -> CheckUpUi(rows, rows.isFinished) } }
        val actions = CheckStepActions(
            usePath = { events += "path $it" },
            again = { events += "again" },
            goOn = { events += "go on" },
        )
        // The focus of US-011.8 is for a keyboard; in touch mode nothing takes it.
        val inputMode = LocalInputModeManager.current
        SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
        SetupCheck(ui, chosenPath = "", actions = actions)
    }

    private fun open(row: String) = compose.onNodeWithText(row).performScrollTo().performClick()

    private fun shows(text: String) = compose.onNodeWithText(text, substring = true).performScrollTo()
        .assertIsDisplayed()

    private fun checkAllWell() {
        step(ALL_WELL)
        shows("Computer answers")
        shows("/usr/bin/claude")
        shows("Default mode: default")
        compose.onNodeWithText("Continue").assertIsFocused().performClick()
        compose.onNodeWithText("Check again").performClick()
        assertEquals(listOf("go on", "again"), events)
    }

    @Test
    fun everyRowPassedAndContinueHasTheFocus() = checkAllWell()

    @Test
    @Config(sdk = [36], qualifiers = WIDE)
    fun aWideWindowShowsTheSameRows() = checkAllWell()

    @Test
    fun whileItRunsThereIsNoWayToRunItTwice() {
        step(CheckFindings(Reach.Online))
        compose.onNodeWithText("Check again").assertDoesNotExist()
        compose.onNodeWithText("Continue").assertIsDisplayed()
        compose.onAllNodesWithText("Checking…").onFirst().assertExists()
    }

    @Test
    fun beforeTheFirstRowThereIsOnlyTheWayOn() {
        step(null)
        compose.onNodeWithText("Computer answers").assertDoesNotExist()
        compose.onNodeWithText("Continue").assertIsDisplayed()
    }

    @Test
    fun aMissingCommandTakesAPath() {
        step(ALL_WELL.copy(computer = COMPUTER.copy(command = CommandFinding.NotFound)))
        open("claude command")
        shows("Install the command on the computer")
        compose.onNode(hasSetTextAction()).performScrollTo().performTextReplacement("/opt/claude")
        compose.onNodeWithText("Use this path").performScrollTo().performClick()
        assertEquals(listOf("path /opt/claude"), events)
    }

    @Test
    fun aNewerVersionNamesWhatIsOff() {
        val newer = COMPUTER.copy(versionText = "2.1.400")
        step(ALL_WELL.copy(computer = newer, featuresOff = setOf(VersionedFeature.Rewind)))
        shows("2.1.400 is newer than tested")
        open("Version")
        shows("Off until an update: Rewind")
    }

    @Test
    fun aNewerVersionWithNothingOffHasNoSuchLine() {
        step(ALL_WELL.copy(computer = COMPUTER.copy(versionText = "2.1.400")))
        open("Version")
        shows("Terminal always works")
        compose.onNodeWithText("Off until an update", substring = true).assertDoesNotExist()
    }

    @Test
    fun sessionsThatAreOffSayWhy() {
        step(ALL_WELL.copy(sessions = SessionsFinding.Off(BackgroundReason.Setting)))
        shows("disableAgentView")
        compose.onNodeWithContentDescription("Failed").assertExists()
    }

    @Test
    fun aFailedCommandShowsWhatItWrote() {
        step(ALL_WELL.copy(sessions = SessionsFinding.Fails("not signed in")))
        shows("not signed in")
    }

    @Test
    fun cardsThatAreNotSetUpOfferNothingWithoutAScreenForThem() {
        step(ALL_WELL.copy(cards = CardsFinding.Off, withCards = true))
        open("Approval cards")
        shows("requests are answered at the computer")
        compose.onNodeWithText("Set up approvals").assertDoesNotExist()
    }

    @Test
    fun anUnreachableComputerFailsOneRowAndSkipsTheRest() {
        step(CheckFindings(Reach.Unreachable))
        shows("No answer. Is it on")
        compose.onNodeWithContentDescription("Failed").assertExists()
    }
}
