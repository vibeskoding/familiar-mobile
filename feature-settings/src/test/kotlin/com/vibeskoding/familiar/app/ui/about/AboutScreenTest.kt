package com.vibeskoding.familiar.app.ui.about

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.presentation.about.AboutLink
import com.vibeskoding.familiar.app.presentation.about.AboutUi
import com.vibeskoding.familiar.app.presentation.about.UsageUi
import com.vibeskoding.familiar.core.text.LicenceText
import com.vibeskoding.familiar.core.update.AppVersion
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp")
class AboutScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val opened = mutableListOf<AboutLink>()
    private val ui = AboutUi(
        version = AppVersion("1.2.3", 45),
        looksForUpdates = false,
        licences = listOf(
            LicenceText("NOTICE.md", listOf("# Notices", "")),
            LicenceText("ISC-bcrypt.txt", listOf("ISC")),
        ),
    )

    private var tools: AboutTools? = null

    private fun show(ui: AboutUi = this.ui, hasBrowser: Boolean = true) = compose.setContent {
        FamiliarTheme {
            AboutScreen(ui, back = {}, browse = {
                opened += it
                hasBrowser
            }, tools = tools)
        }
    }

    private val done = mutableListOf<String>()

    private fun toolsFor(usage: UsageUi, failed: Boolean = false) =
        AboutTools(usage, failed, { done += "reset" }, { done += it })

    private fun reach(text: String) = compose.onNodeWithText(text, substring = true).also {
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(text, substring = true))
    }

    @Test
    fun itShowsTheVersionTheDisclaimerAndEveryConnection() {
        show()
        compose.onNodeWithText("Familiar 1.2.3 (build 45)", substring = true).assertIsDisplayed()
        reach("independent, unofficial app").assertIsDisplayed()
        reach("over SSH").assertIsDisplayed()
        reach("Updates off").assertIsDisplayed()
        reach("Nothing is sent to us").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp")
    fun onAWideWindowTheTextKeepsAReadingWidthAndStandsInTheMiddle() {
        show()

        val disclaimer = compose.onNodeWithText("Works with Claude Code", substring = true).getUnclippedBoundsInRoot()
        assertTrue(disclaimer.right - disclaimer.left <= 720.dp, "as wide as ${disclaimer.right - disclaimer.left}")
        assertTrue(disclaimer.left >= (1280.dp - 720.dp) / 2, "starts at ${disclaimer.left}")

        reach("ISC-bcrypt.txt").performClick()
        val line = compose.onNodeWithText("ISC").getUnclippedBoundsInRoot()
        assertTrue(line.left >= (1280.dp - 720.dp) / 2, "starts at ${line.left}")
    }

    @Test
    fun aBuildThatLooksForUpdatesNamesGitHub() {
        show(ui.copy(looksForUpdates = true))
        reach("GitHub, to look for a new version").assertIsDisplayed()
    }

    @Test
    fun aLinkOpensOnlyAfterATap() {
        show()
        reach("Saweria")
        assertEquals(emptyList(), opened)
        reach("Support on Saweria").performClick()
        assertEquals(listOf(AboutLink.Saweria), opened)
        compose.onNodeWithText("No browser opened", substring = true).assertDoesNotExist()
    }

    @Test
    fun withoutABrowserTheAddressShows() {
        show(hasBrowser = false)
        reach("Support on Saweria").performClick()
        reach("No browser opened. The address is https://saweria.co/ifundeasy").assertIsDisplayed()
    }

    @Test
    fun aLicenceOpensAndClosesAgain() {
        show()
        reach("ISC-bcrypt.txt").performClick()
        compose.onNodeWithText("ISC").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Familiar 1.2.3 (build 45)", substring = true).assertExists()
    }

    @Test
    fun theNumbersShowAndAreResetOnlyAfterAConfirmation() {
        tools = toolsFor(UsageUi(3, 12, 11, messagesSent = 7, cardsAnswered = null, sessionsOpened = null))
        show()
        reach("Days used in the last 7 days: 3").assertIsDisplayed()
        reach("Days without a crash: 11 of 12").assertIsDisplayed()
        reach("Messages sent: 7").assertIsDisplayed()
        compose.onNodeWithText("Cards answered", substring = true).assertDoesNotExist()
        reach("Reset counters").performClick()
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(emptyList(), done)
        reach("Reset counters").performClick()
        compose.onAllNodesWithText("Reset counters").onLast().performClick()
        assertEquals(listOf("reset"), done)
    }

    @Test
    fun theExportAsksForAZipAndSaysWhenItFailed() {
        tools = toolsFor(UsageUi(0, 0, 0, null, null, null), failed = true)
        show()
        reach("Export diagnostics").performClick()
        assertEquals(listOf("familiar-diagnostics.zip"), done)
        reach("could not be saved").assertIsDisplayed()
    }
}
