package com.vibeskoding.familiar.app.ui.report

import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipe
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.presentation.report.Paste
import com.vibeskoding.familiar.app.presentation.report.ReportFailure
import com.vibeskoding.familiar.app.presentation.report.ReportPicture
import com.vibeskoding.familiar.app.presentation.report.ReportUi
import com.vibeskoding.familiar.app.presentation.report.SentReport
import com.vibeskoding.familiar.app.testing.assertEveryLookHolds
import com.vibeskoding.familiar.core.design.DisplayDensity
import com.vibeskoding.familiar.core.report.Blackout
import com.vibeskoding.familiar.core.report.Problem
import com.vibeskoding.familiar.core.report.ProblemCode
import com.vibeskoding.familiar.core.report.ReportFeature
import com.vibeskoding.familiar.core.report.ReportForm
import com.vibeskoding.familiar.core.report.issueReportOf
import com.vibeskoding.familiar.core.report.redact.Redactor
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h700dp-mdpi")
class ReportScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val events = mutableListOf<String>()
    private val boxes = mutableListOf<Blackout>()
    private val actions = ReportActions(
        back = { events += "back" },
        draft = DraftActions(
            pick = { events += "pick ${it.code.key}" },
            pickNone = { events += "none" },
            pickFeature = { events += "feature ${it.key}" },
            write = {},
            hide = { events += "hide $it" },
            hideNothing = { events += "show" },
        ),
        pictures = PictureActions(
            add = {},
            edit = { events += "edit $it" },
            blackOut = { _, blackout -> boxes += blackout },
            remove = { events += "remove $it" },
        ),
        leave = LeaveActions(
            check = { _, on -> events += "check $on" },
            open = { events += "open" },
            copyReport = { events += "copy" },
            copyLink = { events += "link" },
            save = { _, _ -> },
            close = { events += "close" },
        ),
        screenshotSetting = { events += "setting" },
    )

    private val problem = Problem(ProblemCode.SendFailed, null, null, 2, 1_000, 2_000, emptyList())
    private val report = issueReportOf(
        ReportForm(problem, ReportFeature.Other, "mail me at a@example.org", "Agent", "Familiar: 1.0"),
        Redactor(),
    )
    private val picture = ReportPicture(1, ImageBitmap(200, 100), Blackout(200, 100))
    private val form = ReportUi(
        problems = listOf(problem),
        picked = problem,
        feature = ReportFeature.Other,
        agent = "Agent",
        note = "mail me at a@example.org",
        report = report,
        isCurrent = true,
        pictures = listOf(picture),
    )

    private fun show(ui: ReportUi, blocks: Boolean = false) =
        compose.setContent { FamiliarTheme { ReportScreen(ui, blocks, actions) } }

    private fun reach(text: String) = compose.onNodeWithText(text, substring = true).also {
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text, substring = true))
    }

    private fun tap(text: String) = reach(text).performClick()

    @Test
    fun itSaysThatIssuesArePublicAndListsWhatWasRecorded() {
        show(form)
        reach("Issues are public").assertIsDisplayed()
        reach("Nothing is sent from the app").assertIsDisplayed()
        reach("2 times").assertIsDisplayed()
        tap("None of these")
        assertEquals(listOf("none"), events)
        compose.onNodeWithText("Feature").assertDoesNotExist()
    }

    @Test
    fun withoutARecordThePersonNamesTheFeature() {
        show(form.copy(problems = emptyList(), picked = null))
        tap("Something else")
        // The sheet of choices scrolls by itself, above the page.
        compose.onAllNodes(hasScrollToNodeAction()).onLast().performScrollToNode(hasText("Terminal"))
        compose.onNodeWithText("Terminal").performClick()
        assertEquals(listOf("feature terminal"), events)
    }

    @Test
    fun theIssuePageOpensOnlyOnceTheReportIsChecked() {
        show(form)
        reach("1 item hidden").assertIsDisplayed()
        reach("Open issue page").assertIsNotEnabled()
        tap("I checked the preview")
        assertEquals(listOf("check true"), events)
    }

    @Test
    fun aCheckedReportOpensAndCanAlwaysBeCopied() {
        show(form.copy(isChecked = true, failure = ReportFailure.NoBrowser))
        tap("Copy report")
        tap("Copy link")
        reach("Open issue page").assertIsEnabled().performClick()
        assertEquals(listOf("copy", "link", "open"), events)
    }

    @Test
    fun picturesAreBlackedOutOrRemovedAndBlockedScreenshotsAreSaid() {
        show(form, blocks = true)
        reach("screenshot-1.png").assertIsDisplayed()
        reach("Remove picture")
        compose.onNodeWithText("Black out").performClick()
        tap("Remove picture")
        reach("are blocked").assertIsDisplayed()
        tap("Open the setting")
        assertEquals(listOf("edit 1", "remove 1", "setting"), events)
    }

    @Test
    fun onceThePageIsOpenTheStepsStayAndCloseEndsTheReport() {
        show(form.copy(sent = SentReport(report, Paste.FromClipboard)))
        reach("on your clipboard").assertIsDisplayed()
        tap("Close")
        assertEquals(listOf("close", "back"), events)
    }

    @Test
    fun leavingByTheBarAfterThePageOpenedEndsTheReport() {
        show(form.copy(sent = SentReport(report, Paste.None)))
        compose.onNodeWithContentDescription("Back").performClick()
        assertEquals(listOf("close", "back"), events)
    }

    @Test
    fun whatWasTypedIsNotWrittenIntoTheSavedStateOfTheApp() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { FamiliarTheme { ReportScreen(form.copy(note = ""), false, actions) } }
        reach("What happened?")
        compose.onNode(hasContentDescription("What happened? (optional)")).performTextInput("private note")
        reach("Text to hide")
        compose.onNode(hasContentDescription("Text to hide")).performTextInput("private name")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("private name", substring = true).assertDoesNotExist()
        reach("What happened?")
        compose.onNodeWithText("private note", substring = true).assertDoesNotExist()
    }

    @Test
    fun withoutNamesNothingCanLeaveAndUnrecognisedChatIsSaid() {
        show(form.copy(isUnsafe = true, report = null, knowsChat = false))
        reach("could not be read").assertIsDisplayed()
        compose.onNodeWithText("Open issue page").assertDoesNotExist()
        compose.onNodeWithText("Copy report").assertDoesNotExist()
        compose.onNodeWithText("familiar-diagnostics.md").assertDoesNotExist()
    }

    @Test
    fun pastedChatThatIsNotRecognisedIsSaid() {
        show(form.copy(knowsChat = false))
        reach("Pasted chat is not recognised").assertIsDisplayed()
    }

    @Test
    fun chatThatIsNoLongerAtHandIsSaidToStayVisible() {
        show(form.copy(knowsChat = true))
        reach("only where it comes from a chat opened recently").assertIsDisplayed()
    }

    @Test
    fun aKeyboardAddsAndMovesABox() {
        show(form.copy(editing = picture.copy(blackout = picture.blackout.addCentred())))
        val canvas = compose.onNodeWithContentDescription("screenshot-1.png with 1 box")
        canvas.requestFocus()
        canvas.performKeyInput {
            pressKey(Key.DirectionRight)
            pressKey(Key.Enter)
            pressKey(Key.Delete)
        }
        val start = picture.blackout.addCentred().boxes.single()
        assertEquals(start.copy(left = start.left + picture.blackout.step), boxes[0].boxes.single())
        assertEquals(2, boxes[1].boxes.size)
    }

    @Test
    fun aDragDrawsABoxInPixelsOfThePicture() {
        show(form.copy(editing = picture))
        compose.onNode(hasContentDescription("screenshot-1.png with 0 boxes")).performTouchInput {
            swipe(center, bottomRight)
        }
        val box = boxes.single().boxes.single()
        assertTrue(box.left in 90..120 && box.top in 45..80, "$box")
        // A finger ends on the last pixel inside the canvas.
        assertTrue(box.left + box.width >= 199 && box.top + box.height >= 99, "$box")
    }

    @Test
    fun theSheetHoldsInEveryLook() = compose.assertEveryLookHolds { ReportScreen(form, true, actions) }

    @Test
    fun thePageAfterwardsAndTheEditorHoldInEveryLook() = compose.assertEveryLookHolds {
        ReportScreen(form.copy(sent = SentReport(report, Paste.FromFile)), false, actions)
    }

    @Test
    fun theEditorHoldsInEveryLook() = compose.assertEveryLookHolds {
        ReportScreen(form.copy(editing = picture), false, actions)
    }

    @Test
    fun theSheetHoldsInEveryLookInCompactToo() = compose.assertEveryLookHolds {
        FamiliarTheme(density = DisplayDensity.Compact) { ReportScreen(form, true, actions) }
    }
}
