package com.vibeskoding.familiar.app.ui.sessions

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.presentation.sessions.BackgroundNotice
import com.vibeskoding.familiar.app.presentation.sessions.ComputerNotice
import com.vibeskoding.familiar.app.presentation.sessions.ComputerTrouble
import com.vibeskoding.familiar.app.presentation.sessions.ListControls
import com.vibeskoding.familiar.app.presentation.sessions.ListEvent
import com.vibeskoding.familiar.app.presentation.sessions.SessionListUi
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.organise.ListFilter
import com.vibeskoding.familiar.core.organise.ListGrouping
import com.vibeskoding.familiar.core.organise.ListSort
import com.vibeskoding.familiar.core.organise.ListView
import com.vibeskoding.familiar.core.organise.SessionGroup
import com.vibeskoding.familiar.core.organise.SessionMarks
import com.vibeskoding.familiar.core.organise.SessionSearch
import com.vibeskoding.familiar.core.organise.overviewOf
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.BackgroundOff
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

/** What a person organises on the list: search, view, groups, archive, and what a session is told to do. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w360dp-h1600dp")
class SessionOrganisingScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val did = mutableListOf<Any>()
    private val actions = SessionListActions(
        onOpen = { did += "open" },
        onCopy = { did += "copy" },
        onRefresh = { did += "refresh" },
        onNewSession = { did += "new session" },
        onComputers = { did += "computers" },
        onAddComputer = { did += "add computer" },
        onComputer = { did += "computer" },
        onSettings = { did += "settings" },
        onMove = { did += "move ${it.ref.sessionId}" },
        onEvent = { did += it },
    )
    private val group = SessionGroup("g", "Release 😀")
    private val running = entry(
        SessionRow(
            sessionId = "run",
            kind = SessionRow.KIND_BACKGROUND,
            state = "working",
            status = "idle",
            pid = 7,
            name = "Fix the parser",
            cwd = "/w/app",
        ),
    )
    private val saved = entry(SessionRow(sessionId = "saved", name = "Old talk", cwd = "/w/lib"))

    private fun entry(row: SessionRow) =
        SessionEntry(SessionRef(1, checkNotNull(SessionId.parse(row.sessionId.orEmpty()).getOrNull())), "desk", row)

    private fun ui(
        controls: ListControls = ListControls(),
        marks: SessionMarks = SessionMarks(),
        entries: List<SessionEntry> = listOf(running, saved),
    ): SessionListUi {
        val search = controls.query?.let { SessionSearch(it) { text -> text } }?.takeUnless { it.matchesAll }
        val sections = overviewOf(entries, controls.projects, marks, ListFilter(controls.view, search))
        return SessionListUi(sections, emptyList(), 1, 0, controls.copy(groups = marks.groups), search = search)
    }

    private fun show(ui: SessionListUi) = compose.setContent { SessionListScreen(ui, "agent", actions) }

    private fun openMenuOf(name: String) = compose.onNodeWithText(name).performTouchInput { longClick() }

    private fun tap(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    @Test
    fun aSessionIsRenamedOnlyWithAVisibleName() {
        show(ui())
        openMenuOf("Old talk")
        tap("Rename session…")
        compose.onNodeWithContentDescription("Name").performTextClearance()
        compose.onNodeWithText("Save").performClick()
        compose.onNodeWithText("Enter a name").assertIsDisplayed()
        assertEquals(emptyList(), did)
        compose.onNodeWithContentDescription("Name").performTextInput("-x")
        compose.onNodeWithText("Save").performClick()
        assertEquals(listOf<Any>(ListEvent.Rename(saved, "-x")), did)
    }

    @Test
    fun killAsksFirstAndStopDoesNot() {
        show(ui())
        openMenuOf("Fix the parser")
        tap("Kill…")
        compose.onNodeWithText("Kill “Fix the parser”?").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(emptyList(), did)
        openMenuOf("Fix the parser")
        tap("Stop")
        openMenuOf("Fix the parser")
        tap("Restart")
        assertEquals(listOf<Any>(ListEvent.Stop(listOf(running)), ListEvent.Restart(running)), did)
    }

    @Test
    fun aSavedSessionCannotBeStopped() {
        show(ui())
        openMenuOf("Old talk")
        listOf("Stop", "Kill…", "Restart", "Remove from group").forEach {
            compose.onNodeWithText(it).assertDoesNotExist()
        }
    }

    @Test
    fun aSessionThatWorksSaysWhyItCannotMove() {
        val busy = running.copy(row = running.row.copy(status = "busy"))
        show(ui(ListControls(projects = mapOf(1L to "/w/lib")), entries = listOf(busy, saved)))
        openMenuOf("Fix the parser")
        compose.onNodeWithText("Move to folder… · It is working").assertIsNotEnabled()
        compose.onNodeWithText("Move to current project · It is working").assertIsNotEnabled()
    }

    @Test
    fun aSessionOfTheCurrentProjectOnlyMovesElsewhere() {
        show(ui(ListControls(projects = mapOf(1L to "/w/lib/"))))
        openMenuOf("Old talk")
        compose.onNodeWithText("Move to current project").assertDoesNotExist()
        tap("Move to folder…")
        openMenuOf("Fix the parser")
        tap("Move to current project")
        compose.onNodeWithText("Move “Fix the parser”?").assertIsDisplayed()
        assertEquals(listOf<Any>("move saved"), did)
        compose.onNodeWithText("Stop and move").performClick()
        assertEquals(listOf("move saved", ListEvent.Move(running, "/w/lib/")), did)
    }

    @Test
    fun withoutAConnectionOnlyThePhonePartWorks() {
        val offline = ComputerNotice(1, "desk", ComputerTrouble.Offline(null), readAtMillis = 0)
        show(ui().copy(notices = listOf(offline)))
        openMenuOf("Fix the parser")
        compose.onNodeWithText("Rename session… · Needs a connection").assertIsNotEnabled()
        compose.onNodeWithText("Stop").assertIsNotEnabled()
        tap("Archive")
        assertEquals(listOf<Any>(ListEvent.Archive(listOf(running.ref))), did)
    }

    @Test
    fun aComputerWithoutBackgroundSessionsSaysWhyAndCanBeLeftSo() {
        val notice = BackgroundNotice(1, "desk", BackgroundOff.TooOld, isAccepted = false)
        var shown by mutableStateOf(ui(entries = listOf(saved)).copy(background = listOf(notice)))
        compose.setContent { SessionListScreen(shown, "agent", actions) }
        compose.onNodeWithText("older than 2.1.139", substring = true).assertIsDisplayed()
        openMenuOf("Old talk")
        compose.onNodeWithText("Rename session… · Background sessions are off").assertIsNotEnabled()
        tap("Archive")
        compose.onNodeWithText("Keep disabled").performClick()
        shown = shown.copy(background = listOf(notice.copy(isAccepted = true)))
        compose.onNodeWithText("older than 2.1.139", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Why?").performClick()
        val expected = listOf(ListEvent.KeepBackgroundOff(1), ListEvent.ExplainBackground(1))
        assertEquals<List<Any>>(expected, did.drop(1))
    }

    @Test
    fun theArchiveIsClosedUntilItIsOpened() {
        show(ui(marks = SessionMarks(archived = setOf(saved.ref))))
        compose.onNodeWithText("Old talk").assertDoesNotExist()
        compose.onNodeWithText("Archived").performClick()
        openMenuOf("Old talk")
        tap("Unarchive")
        compose.onNodeWithContentDescription("More actions for Archived").performClick()
        tap("Unarchive all")
        assertEquals(List<Any>(2) { ListEvent.Unarchive(listOf(saved.ref)) }, did)
    }

    @Test
    fun aSearchMarksItsFieldAndOpensEveryPart() {
        val controls = ListControls(query = "old")
        show(ui(controls, SessionMarks(archived = setOf(saved.ref))))
        compose.onNodeWithText("Old talk").assertIsDisplayed()
        compose.onNodeWithText("Fix the parser").assertDoesNotExist()
        compose.onNodeWithContentDescription("Search sessions").performTextInput("x")
        compose.onNodeWithContentDescription("More actions for Archived").performClick()
        compose.onNodeWithText("Unarchive all").assertDoesNotExist()
        tap("Collapse all")
        compose.onNodeWithText("Old talk").assertDoesNotExist()
        assertEquals<Any>(ListEvent.Search("old"), did.first())
    }

    @Test
    fun aSearchThatFindsNothingSaysForWhat() {
        show(ui(ListControls(query = "zzz")))
        compose.onNodeWithText("No session contains “zzz”").assertIsDisplayed()
        compose.onNodeWithText("Start a session").assertDoesNotExist()
    }

    @Test
    fun aViewThatHidesEverythingIsNotCalledEmpty() {
        show(ui(ListControls(ListView(isBackgroundOnly = true)), entries = listOf(saved)))
        compose.onNodeWithText("No session matches this view").assertIsDisplayed()
    }

    @Test
    fun theViewIsChosenInTheMenu() {
        show(ui())
        val expected = mapOf(
            "Group by project" to ListView(ListGrouping.Project),
            "Background only" to ListView(isBackgroundOnly = true),
        )
        expected.forEach { (label, _) ->
            compose.onNodeWithContentDescription("More actions").performClick()
            tap(label)
        }
        compose.onNodeWithContentDescription("More actions").performClick()
        tap("Sort…")
        tap("Name Z → A")
        val shown = expected.values + ListView(sort = ListSort.NameDown)
        assertEquals<List<Any>>(shown.map { ListEvent.Show(it) }, did)
    }

    @Test
    fun aSessionGoesIntoAGroupAndOutOfIt() {
        val project = ListControls(ListView(ListGrouping.Project))
        var shown by mutableStateOf(ui(project, SessionMarks(groups = listOf(group))))
        compose.setContent { SessionListScreen(shown, "agent", actions) }
        openMenuOf("Old talk")
        tap("Move to group…")
        tap("Release 😀")
        shown = ui(project, SessionMarks(groups = listOf(group), member = mapOf(saved.ref to "g")))
        compose.onNodeWithText("Release 😀").assertIsDisplayed()
        openMenuOf("Old talk")
        tap("Remove from group")
        val session = listOf(saved.ref)
        assertEquals(listOf<Any>(ListEvent.Assign(session, "g"), ListEvent.Assign(session, null)), did)
    }

    @Test
    fun aNewGroupTakesTheSessionAndADeletedOneAsksNothing() {
        show(ui(marks = SessionMarks(groups = listOf(group))))
        openMenuOf("Old talk")
        tap("Move to group…")
        tap("New group")
        compose.onNodeWithContentDescription("Name").performTextInput("mine")
        compose.onNodeWithText("Save").performClick()
        assertEquals(listOf<Any>(ListEvent.NewGroup("mine", listOf(saved.ref))), did)
    }

    @Test
    fun aWholePartIsStoppedAndNamesTheOnesThatWork() {
        val busy = entry(running.row.copy(sessionId = "busy", name = "Long job", status = "busy"))
        show(ui(ListControls(ListView(ListGrouping.Project)), entries = listOf(running, busy)))
        compose.onNodeWithContentDescription("More actions for app").performClick()
        tap("Kill all…")
        compose.onNodeWithText("Kill 2 sessions?").assertIsDisplayed()
        compose.onNodeWithText("1 of them is working: Long job").assertIsDisplayed()
        compose.onNodeWithText("Kill").performClick()
        val stopped = (did.single() as ListEvent.Stop).sessions.map { it.ref }
        assertEquals(setOf(running.ref, busy.ref), stopped.toSet())
    }
}
