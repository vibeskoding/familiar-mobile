package com.vibeskoding.familiar.app.ui.sessions

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.presentation.sessions.DeleteQuestion
import com.vibeskoding.familiar.app.presentation.sessions.DismissQuestion
import com.vibeskoding.familiar.app.presentation.sessions.ListEvent
import com.vibeskoding.familiar.app.presentation.sessions.OutputPage
import com.vibeskoding.familiar.app.presentation.sessions.OutputState
import com.vibeskoding.familiar.app.presentation.sessions.PlannedDelete
import com.vibeskoding.familiar.app.presentation.sessions.TrashState
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.DeletePlan
import com.vibeskoding.familiar.core.session.PlannedItem
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.session.TrashEntry
import com.vibeskoding.familiar.core.session.TrashItem
import com.vibeskoding.familiar.core.session.TrashKind
import com.vibeskoding.familiar.core.session.TrashManifest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w360dp-h740dp")
class TrashAndOutputScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val did = mutableListOf<Any>()
    private val actions = SessionListActions(
        onOpen = {},
        onCopy = { did += it },
        onRefresh = {},
        onNewSession = {},
        onComputers = {},
        onAddComputer = {},
        onComputer = {},
        onSettings = {},
        onEvent = { did += it },
        onTerminal = { did += it },
    )
    private val session = SessionEntry(
        SessionRef(1, checkNotNull(SessionId.parse("a").getOrNull())),
        "desk",
        SessionRow(sessionId = "a", name = "Old talk 😀", kind = SessionRow.KIND_BACKGROUND, pid = 7),
    )
    private val item = TrashItem(TrashKind.Transcript, "projects/-w/a.jsonl")
    private val entry = TrashEntry("familiar-20261225T000000Z", TrashManifest("a", "/w/app", "Fix it", 0, listOf(item)))

    @Test
    fun aRunningSessionIsAskedAboutWithStopAndDelete() {
        val plan = DeletePlan("/home/x/.claude", listOf(PlannedItem(item, 2, 1_000)), running = setOf("0a1b2c3d"))
        val question = DeleteQuestion.Ready(listOf(PlannedDelete(session, plan)), elsewhere = 0, unread = 0)
        compose.setContent { DeleteDialog(question) { did += it } }

        compose.onNodeWithText("Stop and delete “Old talk 😀” permanently?").assertIsDisplayed()
        compose.onNodeWithText("Transcript · 2 files", substring = true).assertExists()
        compose.onNodeWithText("Your shared prompt history is not edited", substring = true).assertExists()
        compose.onNodeWithText("Stop and Delete").performClick()
        assertEquals(listOf<Any>(ListEvent.ConfirmDelete), did)
    }

    @Test
    fun aJobThatStaysIsSaidBeforeTheDelete() {
        val plan = DeletePlan("/home/x/.claude", listOf(PlannedItem(item, 1, 10)), jobsLeft = setOf("0a1b2c3d"))
        val question = DeleteQuestion.Ready(listOf(PlannedDelete(session, plan)), elsewhere = 0, unread = 0)
        compose.setContent { DeleteDialog(question) { did += it } }

        compose.onNodeWithText("1 background job cannot be read", substring = true).assertExists()
    }

    @Test
    fun aDismissThatErasesFilesSaysHowManyAndAsks() {
        compose.setContent { DismissDialog(DismissQuestion(session, 3)) { did += it } }

        compose.onNodeWithText("Dismiss “Old talk 😀”?").assertIsDisplayed()
        compose.onNodeWithText("3 files in the scratch folder", substring = true).assertExists()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Dismiss and erase").performClick()
        assertEquals(listOf<Any>(ListEvent.DropDismiss, ListEvent.ConfirmDismiss), did)
    }

    @Test
    fun whileThePlanIsReadThePersonCanStillCancel() {
        compose.setContent { DeleteDialog(DeleteQuestion.Reading) { did += it } }
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(listOf<Any>(ListEvent.DropDelete), did)
    }

    @Test
    fun theTrashShowsEveryStateOfItsComputers() {
        val page = mapOf(
            1L to TrashState.Listed(listOf(entry, TrashEntry("familiar-20261224T000000Z", null))),
            2L to TrashState.Offline,
            3L to TrashState.Listed(emptyList()),
            4L to TrashState.Reading,
        )
        compose.setContent { TrashSheet(page, mapOf(1L to "desk", 2L to "lab")) { did += it } }

        compose.onNodeWithText("Could not read the trash manifest", substring = true).assertExists()
        compose.onNodeWithText("Connect to restore").assertExists()
        compose.onNodeWithText("Trash is empty").assertExists()
        compose.onNodeWithText("Reading the trash…").assertExists()
        compose.onNodeWithText("Fix it").performClick()
        compose.onNodeWithText("Restore “Fix it”?").assertIsDisplayed()
        compose.onNodeWithText("Restore").performClick()
        assertEquals(listOf<Any>(ListEvent.Restore(1, entry)), did)
    }

    @Test
    fun theOutputCanBeCopiedAndLeftForTheTerminal() {
        compose.setContent { OutputSheet(OutputPage(session, OutputState.Shown("npm test")), actions) }

        compose.onNodeWithText("npm test").assertIsDisplayed()
        compose.onNodeWithText("Copy").performClick()
        compose.onNodeWithText("Open in Terminal").performClick()
        assertEquals(listOf<Any>(CopiedText.Sensitive("npm test"), ListEvent.CloseOutput, session.ref), did)
    }

    @Test
    fun anEmptyOutputSaysSoAndOffersNoCopy() {
        compose.setContent { OutputSheet(OutputPage(session, OutputState.Empty), actions) }

        compose.onNodeWithText("No output yet").assertIsDisplayed()
        compose.onNodeWithText("Copy").assertDoesNotExist()
    }
}
