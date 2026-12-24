package com.vibeskoding.familiar.app.ui.approvals

import android.Manifest
import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.presentation.approvals.HistoryState
import com.vibeskoding.familiar.app.presentation.approvals.SessionDecisions
import com.vibeskoding.familiar.host.records.ApprovalDecision
import com.vibeskoding.familiar.host.records.ApprovalEntry
import com.vibeskoding.familiar.host.records.ApprovalOutcome
import com.vibeskoding.familiar.host.records.AuthMethod
import com.vibeskoding.familiar.host.records.LoggedApproval
import com.vibeskoding.familiar.host.security.PersonCheckError
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

/** The states of the other approval screens on a phone; [WideApprovalScreensTest] repeats them on a wide window. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w360dp-h780dp")
open class ApprovalScreensTest {
    @get:Rule
    val compose = createComposeRule()

    private val done = mutableListOf<String>()
    private var history by mutableStateOf<HistoryState>(HistoryState.Loading)
    private val actions = HistoryActions(
        onBack = { done += "back" },
        onMore = { done += "more" },
        onRetry = { done += "retry" },
        onDelete = { done += "delete" },
        timeOf = { "2026-12-24 23:59 +07:00" },
    )

    @Before
    fun grantOverlayPermission() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>())
            .grantPermissions(Manifest.permission.HIDE_OVERLAY_WINDOWS)
    }

    private fun entry(id: Long, decision: ApprovalDecision, reason: String? = null): LoggedApproval {
        val outcome = ApprovalOutcome(decision, reason, AuthMethod.Biometric)
        return LoggedApproval(id, ApprovalEntry(1, "s", "Bash", ByteArray(HASH_BYTES), outcome, id))
    }

    @Test
    fun theHistoryShowsEachOfItsStates() {
        compose.setContent { FamiliarTheme { HistoryScreen(history, actions) } }
        compose.onNodeWithText("Approval history").assertIsDisplayed()
        compose.onNodeWithContentDescription("More actions").assertDoesNotExist()
        history = HistoryState.Failed
        compose.onNodeWithText("Try again").performClick()
        history = HistoryState.Loaded(emptyList(), hasMore = false)
        compose.onNodeWithText("No answers yet").assertIsDisplayed()
        history = HistoryState.Loaded(
            listOf(entry(2, ApprovalDecision.Denied, "ls \u202Ex"), entry(1, ApprovalDecision.Allowed)),
            hasMore = true,
        )
        compose.onNodeWithText("Denied · Bash · 2026-12-24 23:59 +07:00").assertIsDisplayed()
        compose.onNodeWithText("Allowed · Bash · 2026-12-24 23:59 +07:00").assertIsDisplayed()
        compose.onNodeWithText("""ls \u202Ex""").assertIsDisplayed()
        compose.onNodeWithText("Show older").performClick()
        assertEquals(listOf("retry", "more"), done)
    }

    @Test
    fun theHistoryIsDeletedOnlyAfterAConfirmation() {
        history = HistoryState.Loaded(listOf(entry(1, ApprovalDecision.Allowed)), hasMore = false)
        compose.setContent { FamiliarTheme { HistoryScreen(history, actions) } }
        compose.onNodeWithContentDescription("More actions").performClick()
        compose.onNodeWithText("Delete history").performClick()
        compose.waitForIdle()
        assertEquals(emptyList(), done)
        compose.onNodeWithText("All entries are removed from this phone. Nothing changes on your computers.")
            .assertExists()
    }

    @Test
    fun theLockPageSaysWhyItStaysClosed() {
        var problem by mutableStateOf<PersonCheckError?>(null)
        compose.setContent { FamiliarTheme { LockPage(problem, { done += "unlock" }, { done += "off" }) } }
        compose.onNodeWithText("Familiar is locked").assertIsDisplayed()
        compose.onNodeWithText("Unlock").performClick()
        listOf(null, PersonCheckError.Cancelled, PersonCheckError.LockedOut).forEach {
            problem = it
            compose.onNodeWithText("Turn the app lock off").assertDoesNotExist()
        }
        problem = PersonCheckError.NotSetUp
        compose.onNodeWithText("Turn the app lock off").performClick()
        assertEquals(listOf("unlock", "off"), done)
    }

    @Test
    fun aRequestWithoutACardPointsToTheTerminal() {
        var shown by mutableStateOf(SessionDecisions())
        compose.setContent { FamiliarTheme { SessionCards(shown, { _, _ -> }, { done += "terminal" }) } }
        compose.onNodeWithText("Open Terminal").assertDoesNotExist()
        shown = SessionDecisions(terminalOnly = true)
        compose.onNodeWithText("Open Terminal").performClick()
        assertEquals(listOf("terminal"), done)
    }

    @Test
    fun aRequestThatIsGoneSaysSo() {
        compose.setContent { FamiliarTheme { DecisionScreen(null, { _, _ -> }, {}, { done += "back" }) } }
        compose.onNodeWithText("This request no longer exists").assertIsDisplayed()
        compose.onNodeWithText("It may have been answered on your computer.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        assertEquals(listOf("back"), done)
    }

    private companion object {
        const val HASH_BYTES = 32
    }
}

@Config(sdk = [36], qualifiers = "w1000dp-h700dp")
class WideApprovalScreensTest : ApprovalScreensTest()
