package com.vibeskoding.familiar.app.ui.sessions

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.presentation.sessions.ComputerNotice
import com.vibeskoding.familiar.app.presentation.sessions.ComputerTrouble
import com.vibeskoding.familiar.app.presentation.sessions.ListProblem
import com.vibeskoding.familiar.app.presentation.sessions.SessionListUi
import com.vibeskoding.familiar.core.connection.OfflineReason
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.organise.overviewOf
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

private const val COMPACT = "w360dp-h740dp"
private const val EXPANDED = "w1280dp-h800dp"

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = COMPACT)
class SessionListScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val did = mutableListOf<String>()
    private val actions = SessionListActions(
        onOpen = { did += "open ${it.computerId}/${it.sessionId}" },
        onCopy = { did += "$it" },
        onRefresh = { did += "refresh" },
        onNewSession = { did += "new session" },
        onComputers = { did += "computers" },
        onAddComputer = { did += "add computer" },
        onComputer = { did += "computer $it" },
        onSettings = { did += "settings" },
    )

    private val waiting = SessionRow(
        sessionId = "wait",
        kind = SessionRow.KIND_BACKGROUND,
        state = "blocked",
        waitingFor = "permission prompt",
        title = "Fix the parser",
        cwd = "/w/app",
        lastActivity = 0,
        olderJobs = 2,
    )
    private val saved = SessionRow(sessionId = "saved", endState = "done", title = "Old talk 😀", cwd = "/w/lib")

    private fun entry(row: SessionRow, computer: Long = 1) = SessionEntry(
        SessionRef(computer, checkNotNull(SessionId.parse(row.sessionId.orEmpty()).getOrNull())),
        if (computer == 1L) "desk" else "lab",
        row,
    )

    private fun ui(vararg entries: SessionEntry, computers: Int = 1) =
        SessionListUi(overviewOf(entries.toList()), emptyList(), computers, nowMillis = 300_000)

    private fun show(ui: SessionListUi) =
        compose.setContent { SessionListScreen(ui, commandName = "agent", actions = actions) }

    private fun assertBothSections() {
        show(ui(entry(waiting), entry(saved)))
        compose.onNodeWithText("Fix the parser").assertIsDisplayed()
        compose.onNodeWithText("Waiting for: permission prompt", substring = true).assertExists()
        compose.onNodeWithText("Old talk 😀").assertIsDisplayed()
        compose.onNodeWithContentDescription("Needs you, outside the project folder", substring = true).assertExists()
    }

    @Test
    fun sessionsAreShownOnAPhone() = assertBothSections()

    @Test
    @Config(qualifiers = EXPANDED)
    fun sessionsAreShownOnAWideWindow() = assertBothSections()

    @Test
    fun aTapOpensTheSessionOfItsComputer() {
        show(ui(entry(waiting), entry(waiting, computer = 2), computers = 2))
        compose.onNodeWithText("app · lab").performClick()
        assertEquals(listOf("open 2/wait"), did)
    }

    @Test
    fun aLongPressCopiesTheFolderWithCare() {
        show(ui(entry(waiting)))
        compose.onNodeWithText("Fix the parser").performTouchInput { longClick() }
        compose.onNodeWithText("Copy title").assertIsDisplayed()
        compose.onNodeWithText("Copy session id").assertIsDisplayed()
        compose.onNodeWithText("Copy folder").performClick()
        assertEquals(listOf("${CopiedText.Sensitive("/w/app")}"), did)
    }

    @Test
    fun aRowSaysHowManyAgentsRunAndNothingWithoutOne() {
        show(ui(entry(waiting.copy(runningAgents = 2)), entry(saved)))
        compose.onNodeWithText("2 agents", substring = true).assertExists()
        compose.onNodeWithText("0 agent", substring = true).assertDoesNotExist()
    }

    @Test
    fun theDetailsNameEveryKnownFact() {
        show(ui(entry(waiting)))
        compose.onNodeWithText("Fix the parser").performTouchInput { longClick() }
        compose.onNodeWithText("Details").performClick()
        compose.onNodeWithText("/w/app").assertExists()
        compose.onNodeWithText("Not running").assertExists()
        compose.onNodeWithText("Also hides 2 older jobs of this conversation").assertExists()
    }

    @Test
    fun aClosedSectionHidesOnlyItsRows() {
        show(ui(entry(waiting), entry(saved)))
        compose.onNodeWithText("Recent").performClick()
        compose.onNodeWithText("Old talk 😀").assertDoesNotExist()
        compose.onNodeWithText("Fix the parser").assertIsDisplayed()
    }

    @Test
    fun aListThatIsNotKnownYetIsLoadingAndNotEmpty() {
        show(SessionListUi(null, emptyList(), computerCount = 1, nowMillis = 0))
        compose.onNodeWithText("Reading the sessions…").assertIsDisplayed()
        compose.onNodeWithText("No sessions yet").assertDoesNotExist()
        compose.onNodeWithText("No computer yet").assertDoesNotExist()
    }

    @Test
    fun aComputerWithoutSessionsIsEmptyAndNotLoading() {
        show(ui())
        compose.onNodeWithText("No sessions yet").assertIsDisplayed()
        compose.onNodeWithText("Reading the sessions…").assertDoesNotExist()
    }

    @Test
    fun aProblemWithTheCommandNamesIt() {
        val notices = listOf(ListProblem.NoCommand, ListProblem.CommandFailed(3, "no such option"))
            .mapIndexed { at, problem -> ComputerNotice(at + 1L, "c$at", ComputerTrouble.NoList(problem), null) }
        show(ui(entry(saved), computers = 2).copy(notices = notices))
        compose.onNodeWithText("c0: The agent command", substring = true).assertExists()
        compose.onNodeWithText("no such option", substring = true).assertExists()
        compose.onNodeWithText("Old talk 😀").assertIsDisplayed()
    }

    @Test
    fun noComputerAsksForOne() {
        show(SessionListUi(emptyList(), emptyList(), computerCount = 0, nowMillis = 0))
        compose.onNodeWithText("No computer yet").assertIsDisplayed()
        compose.onNodeWithText("Add computer").performClick()
        assertEquals(listOf("add computer"), did)
    }

    @Test
    fun aComputerThatNeedsThePersonOffersItsPageAndTheOldListStays() {
        val notice = ComputerNotice(1, "desk", ComputerTrouble.Offline(OfflineReason.SignInRefused), 0)
        show(ui(entry(saved)).copy(notices = listOf(notice)))
        compose.onNodeWithText("Old talk 😀").assertIsDisplayed()
        compose.onNodeWithText("desk: The computer refused", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Open computer").performClick()
        assertEquals(listOf("computer 1"), did)
    }

    @Test
    fun aListProblemCanBeTriedAgainAndAReconnectNeedsNoButton() {
        val noList = ComputerNotice(1, "desk", ComputerTrouble.NoList(ListProblem.TooSlow), null)
        val again = ComputerNotice(2, "lab", ComputerTrouble.Reconnecting(2), null)
        show(ui(entry(saved), computers = 2).copy(notices = listOf(noList, again)))
        compose.onNodeWithText("lab: ", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Retry now").performClick()
        assertEquals(listOf("refresh"), did)
    }

    @Test
    fun aLongPullAtTheTopReadsTheListAgainAndAShortOneDoesNot() {
        show(ui(entry(waiting), entry(saved)))
        compose.onNodeWithText("Fix the parser").performTouchInput { swipeDown(center.y, center.y + 40f) }
        assertEquals(emptyList(), did)
        compose.onNodeWithText("Fix the parser").performTouchInput { swipeDown(center.y, center.y + 500f) }
        assertEquals(listOf("refresh"), did)
    }

    @Test
    fun aNewSessionIsOneTapAwayWithAndWithoutSessions() {
        show(ui())
        compose.onNodeWithContentDescription("New session").performClick()
        compose.onNodeWithText("Start a session").performClick()
        assertEquals(listOf("new session", "new session"), did)
    }
}
