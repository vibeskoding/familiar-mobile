package com.vibeskoding.familiar.app.ui.sessions

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.presentation.sessions.ListControls
import com.vibeskoding.familiar.app.presentation.sessions.ListEvent
import com.vibeskoding.familiar.app.presentation.sessions.ProjectUi
import com.vibeskoding.familiar.app.presentation.sessions.RemovalsUi
import com.vibeskoding.familiar.app.presentation.sessions.SessionListUi
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.organise.projectOverviewOf
import com.vibeskoding.familiar.core.project.ProjectRef
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w360dp-h1600dp")
class ProjectScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val did = mutableListOf<Any>()
    private val project = ProjectRef(1, "/w/app 😀")
    private val actions = SessionListActions(
        onOpen = { did += "open" },
        onCopy = { did += it },
        onRefresh = {},
        onNewSession = {},
        onComputers = {},
        onAddComputer = {},
        onComputer = {},
        onSettings = {},
        onEvent = { did += it },
        onNewSessionIn = { did += "new in ${it.folder}" },
        onTool = { tool, session -> did += "$tool ${session.sessionId}" },
    )

    private fun entry(id: String, folder: String, at: Long = 0) = SessionEntry(
        SessionRef(1, checkNotNull(SessionId.parse(id).getOrNull())),
        "desk",
        SessionRow(sessionId = id, kind = SessionRow.KIND_BACKGROUND, state = "done", name = id, cwd = folder)
            .copy(lastActivity = at),
    )

    private fun ui(entries: List<SessionEntry>, controls: ListControls = ListControls()) = SessionListUi(
        sections = projectOverviewOf(entries, project),
        notices = emptyList(),
        computerCount = 1,
        nowMillis = 0,
        controls = controls.copy(computers = mapOf(1L to "desk")),
    )

    private fun show(ui: SessionListUi) =
        compose.setContent { ProjectScreen(ProjectUi(project, ui), actions, { did += "back" }) }

    private fun tap(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    @Test
    fun aProjectWithoutSessionsOffersToStartOneAndNoFiles() {
        show(ui(emptyList()))
        compose.onNodeWithText("No session in this folder yet.").assertIsDisplayed()
        compose.onNodeWithText("Files").assertDoesNotExist()
        compose.onNodeWithText("/w/app 😀").assertIsDisplayed()
        compose.onNodeWithText("New session").performClick()
        assertEquals(listOf<Any>("new in /w/app 😀"), did)
    }

    @Test
    fun theFilesAreThoseOfTheNewestSessionInTheFolderItself() {
        val below = entry("below", "${project.folder}/src/api", at = 9)
        show(ui(listOf(entry("old", project.folder, 1), entry("new", project.folder + "/", 2), below)))
        compose.onNodeWithText("src/api").assertIsDisplayed()
        compose.onNodeWithText("This folder").assertIsDisplayed()
        compose.onNodeWithText("Files").performClick()
        compose.onNodeWithText("Changes").performClick()
        assertEquals(listOf<Any>("Files new", "Changes new"), did)
    }

    @Test
    fun aProjectIsNamedPinnedAndMadeTheCurrentOne() {
        show(ui(emptyList(), ListControls(aliases = mapOf(project to "Mine"))))
        compose.onNodeWithText("Mine").assertIsDisplayed()
        listOf("Set as current project", "Pin", "Short name…").forEach {
            compose.onNodeWithContentDescription("More actions").performClick()
            tap(it)
        }
        compose.onNodeWithContentDescription("Name").performTextClearance()
        compose.onNodeWithText("Save").performClick()
        val expected =
            listOf(ListEvent.ChooseProject(project), ListEvent.PinProject(project), ListEvent.NameProject(project, ""))
        assertEquals<List<Any>>(expected, did)
    }

    @Test
    fun theCurrentPinnedProjectOffersOnlyTheOtherWay() {
        show(ui(emptyList(), ListControls(projects = mapOf(1L to project.folder), pinned = setOf(project))))
        compose.onNodeWithContentDescription("More actions").performClick()
        compose.onNodeWithText("Set as current project").assertDoesNotExist()
        tap("Unpin")
        assertEquals(listOf<Any>(ListEvent.UnpinProject(project)), did)
    }

    @Test
    fun aDismissedSessionCanBeTakenBack() {
        val (first, second) = entry("first", "/w") to entry("second", "/w")
        compose.setContent { RemovalBar(RemovalsUi(listOf(first), secondsLeft = 59), { did += it }) }
        compose.onNodeWithText("Removed “first”. It will be deleted from the list in 59 s.").assertIsDisplayed()
        compose.onNodeWithText("Restore").performClick()
        assertEquals(listOf<Any>(ListEvent.TakeBack(listOf(first.ref))), did)
        assertEquals(2, RemovalsUi(listOf(first, second), 1).sessions.size)
    }

    @Test
    fun severalRemovalsAreTakenBackTogether() {
        val sessions = listOf(entry("first", "/w"), entry("second", "/w"))
        compose.setContent { RemovalBar(RemovalsUi(sessions, secondsLeft = 3), { did += it }) }
        compose.onNodeWithText("2 removals pending").assertIsDisplayed()
        compose.onNodeWithText("Restore all").performClick()
        assertEquals(listOf<Any>(ListEvent.TakeBack(sessions.map { it.ref })), did)
    }

    @Test
    fun onlyABackgroundSessionIsDismissed() {
        val running = entry("job", project.folder)
        val saved = entry("saved", project.folder).let { it.copy(row = it.row.copy(kind = null)) }
        show(ui(listOf(running, saved)))
        compose.onNodeWithText("saved").performTouchInput { longClick() }
        compose.onNodeWithText("Dismiss background…").assertDoesNotExist()
        compose.onNodeWithText("Details").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Close").performClick()
        compose.onNodeWithText("job").performTouchInput { longClick() }
        tap("Dismiss background…")
        assertEquals(listOf<Any>(ListEvent.Dismiss(running)), did)
    }
}
