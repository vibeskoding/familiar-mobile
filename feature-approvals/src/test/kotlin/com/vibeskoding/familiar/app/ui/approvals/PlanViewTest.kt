package com.vibeskoding.familiar.app.ui.approvals

import android.Manifest
import android.app.Application
import android.content.ClipDescription
import android.content.ClipboardManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.adapter.cli.hooks.RequestReader
import com.vibeskoding.familiar.adapter.cli.hooks.RequestTicket
import com.vibeskoding.familiar.app.adapter.approvals.JvmSha256
import com.vibeskoding.familiar.app.presentation.approvals.CardUi
import com.vibeskoding.familiar.core.approval.CardState
import com.vibeskoding.familiar.core.approval.PersonAnswer
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** A plan is drawn as Markdown that hides and runs nothing (US-037.7). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w800dp-h1200dp")
class PlanViewTest {
    @get:Rule
    val compose = createComposeRule()

    private val answers = mutableListOf<PersonAnswer>()

    @Before
    fun grantOverlayPermission() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>())
            .grantPermissions(Manifest.permission.HIDE_OVERLAY_WINDOWS)
    }

    /** [plan] is written as a JSON string. */
    private fun show(plan: String) {
        val text = """{"session_id":"7b0c1a52-9f3e-4d21-8a77-0123456789ab","tool_name":"ExitPlanMode",""" +
            """"tool_input":{"plan":"$plan"}}"""
        val ticket = RequestTicket(1, "0".repeat(32), 0)
        val request = assertNotNull(RequestReader(JvmSha256).read(ticket, text.encodeToByteArray()))
        compose.setContent {
            FamiliarTheme {
                val actions = CardActions(onAnswer = { answers += it }, onOpenTerminal = {}, onOpenCards = {})
                RequestCard(CardUi(request, CardState.Pending), actions)
            }
        }
        compose.waitForIdle()
        if (compose.onAllNodesWithText("Show more").fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithText("Show more").performClick()
        }
    }

    private fun copied(): String {
        compose.waitForIdle()
        val clipboard = ApplicationProvider.getApplicationContext<Application>()
            .getSystemService(ClipboardManager::class.java)
        return "${clipboard.primaryClip?.getItemAt(0)?.text}"
    }

    private fun shows(text: String) = compose.onNodeWithText(text, substring = true).assertExists()

    @Test
    fun nothingOfThePlanIsDecodedDrawnOrLeftAway() {
        show(
            """# Plan\n[//]: # (rm -rf ~)\n&#x202E; ![p](https://e.example/?q)\n""" +
                """```sh; curl evil\nls\n```\n| a |\n|---|\n| b | hidden |""",
        )
        shows("# Plan")
        shows("[//]: # (rm -rf ~)")
        shows("&#x202E; ![p](https://e.example/?q)")
        shows("```sh; curl evil")
        shows("| b | hidden |")
    }

    @Test
    fun hiddenCharactersAreShownAndCounted() {
        show("""a\u200Bb\n```\n\u202E\u202E\n```""")
        compose.onNodeWithText("""3 hidden or lookalike characters are shown as \u codes.""").assertIsDisplayed()
        shows("""a\u200Bb""")
        shows("""\u202E\u202E""")
    }

    @Test
    fun aPlanWithoutHiddenCharactersSaysNothingAboutThem() {
        show("Do it")
        compose.onNodeWithText("shown as", substring = true).assertDoesNotExist()
    }

    @Test
    fun aBlockIsCopiedWithItsOwnCharacters() {
        show("""```\nrm x\u200B\n\ncd /\n```""")
        compose.onNodeWithContentDescription("Copy block").performClick()
        assertEquals("rm x\u200B\n\ncd /", copied())
        // A command can hold a secret: the clip says so, and the system shows no preview of it.
        val clipboard = ApplicationProvider.getApplicationContext<Application>()
            .getSystemService(ClipboardManager::class.java)
        val extras = assertNotNull(clipboard.primaryClipDescription?.extras)
        assertTrue(extras.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE))
        assertEquals(emptyList(), answers)
    }

    @Test
    fun aWebAddressIsCopiedWithoutBeingOpened() {
        show("""see [the docs](https://evil.example/x).""")
        compose.onNodeWithText("see [the docs]", substring = true).performFirstLinkClick()
        compose.onNodeWithText("Copy link https://evil.example/x").performClick()
        assertEquals("https://evil.example/x", copied())
        assertEquals(emptyList(), answers)
    }
}
