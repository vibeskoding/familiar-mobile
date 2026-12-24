package com.vibeskoding.familiar.app.ui.about

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.presentation.about.AboutLink
import com.vibeskoding.familiar.app.presentation.about.AboutUi
import com.vibeskoding.familiar.app.presentation.about.AppVersion
import com.vibeskoding.familiar.app.presentation.about.LicenceText
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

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

    private fun show(ui: AboutUi = this.ui, hasBrowser: Boolean = true) = compose.setContent {
        FamiliarTheme {
            AboutScreen(ui, back = {}, browse = {
                opened += it
                hasBrowser
            })
        }
    }

    private fun reach(text: String) = compose.onNodeWithText(text, substring = true).also {
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(text, substring = true))
    }

    @Test
    fun itShowsTheVersionTheDisclaimerAndEveryConnection() {
        show()
        compose.onNodeWithText("Familiar 1.2.3 (build 45)", substring = true).assertIsDisplayed()
        reach("independent, unofficial app").assertIsDisplayed()
        reach("over SSH").assertIsDisplayed()
        reach("does not look for updates").assertIsDisplayed()
        reach("Nothing is sent to us").assertIsDisplayed()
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
}
