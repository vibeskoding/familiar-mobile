package com.vibeskoding.familiar.app.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.vibeskoding.familiar.app.presentation.computers.ComputersState
import com.vibeskoding.familiar.app.presentation.computers.PhoneKeyState
import com.vibeskoding.familiar.app.presentation.computers.SaveResult
import com.vibeskoding.familiar.app.presentation.home.HomeUi
import com.vibeskoding.familiar.app.presentation.sessions.Blocker
import com.vibeskoding.familiar.app.presentation.sessions.ConnectionUi
import com.vibeskoding.familiar.app.presentation.sessions.ListProblem
import com.vibeskoding.familiar.app.presentation.sessions.RetryReason
import com.vibeskoding.familiar.app.presentation.sessions.SessionsUi
import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.ComputerField
import com.vibeskoding.familiar.core.computer.FieldProblem
import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.session.sessionBoard
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Every state of the one screen, at the compact, medium and expanded widths. The host is never contacted. */
class HomeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val studio = Computer(1, "Studio", SshAddress("studio", 22, "user"))
    private val rows = listOf(
        SessionRow(id = "a", name = "Ask me", kind = "background", state = "blocked", waitingFor = "a permission"),
        SessionRow(id = "b", name = "Long job", kind = "background", state = "working", cwd = "/home/user/repo"),
        SessionRow(id = "c", kind = "background", state = "done"),
    )
    private val online = SessionsUi(studio, ConnectionUi.Online, null, sessionBoard(rows), 0L, null)
    private val events = mutableListOf<String>()
    private var ui by mutableStateOf(home(online))
    private var size by mutableStateOf(PHONE)
    private lateinit var windowDensity: Density

    /** The left and right edge of a text, in the dp of the simulated window. */
    private fun edgesOf(text: String): ClosedRange<Dp> {
        val bounds = compose.onNodeWithText(text, substring = true).fetchSemanticsNode().boundsInRoot
        return with(windowDensity) { bounds.left.toDp()..bounds.right.toDp() }
    }

    private fun home(sessions: SessionsUi?) = HomeUi(
        computers = ComputersState.Loaded(listOfNotNull(sessions?.computer)),
        sessions = sessions,
        phoneKey = PhoneKeyState.Ready("key line", "install command"),
    )

    private val actions = HomeActions(
        save = { SaveResult.Invalid(mapOf(ComputerField.Port to FieldProblem.NotAPort)) },
        select = { events += "select ${it.label}" },
        remove = { events += "remove ${it.label}" },
        refresh = { events += "refresh" },
        trustIdentity = { events += "trust" },
        loadPhoneKey = {},
        copy = { events += "copy $it" },
        share = { events += "share $it" },
    )

    private fun show(state: HomeUi, window: DpSize = PHONE, hinge: ClosedRange<Dp>? = null) {
        ui = state
        size = window
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(size)) {
                // The override changes the density to fit the size on the device, so pixels are computed inside it.
                val density = LocalDensity.current
                windowDensity = density
                val fold = hinge?.let {
                    with(density) { Fold(FoldAxis.Vertical, it.start.roundToPx(), it.endInclusive.roundToPx()) }
                }
                FamiliarTheme { HomeScreen(ui, actions, AgentCopy("Works with x", "agent"), fold) }
            }
        }
    }

    private fun seen(text: String) = compose.onNodeWithText(text, substring = true).assertIsDisplayed()

    private fun absent(text: String) = compose.onAllNodesWithText(text, substring = true).assertCountEquals(0)

    @Test
    fun theFirstStartOffersToAddAComputer() {
        show(home(null))
        seen("Works with x")
        compose.onNodeWithText("Add computer").performClick()
        compose.onNodeWithText("Save and connect").performClick()
        seen("Port must be 1 to 65535")
        compose.onNodeWithText("Cancel").performClick()
        seen("Works with x")
    }

    @Test
    fun theListShowsStatesAndFolders() {
        show(home(online))
        seen("Waiting for: a permission")
        seen("Long job")
        seen("repo")
        seen("Untitled session")
        compose.onNodeWithContentDescription("Refresh").performClick()
        assertEquals(listOf("refresh"), events)
    }

    @Test
    fun loadingAndEmptyAreDifferent() {
        show(home(online.copy(sections = null, connection = ConnectionUi.Connecting)))
        seen("Reading the sessions")
        ui = home(online.copy(sections = emptyList()))
        seen("No sessions yet")
    }

    @Test
    fun aLostConnectionKeepsTheListAndSaysWhy() {
        show(home(online.copy(connection = ConnectionUi.Retrying(RetryReason.TimedOut, 2))))
        seen("attempt 2")
        seen("did not answer")
        seen("Long job")
        compose.onNodeWithText("Retry now").performClick()
        assertEquals(listOf("refresh"), events)
    }

    @Test
    fun aProblemWithTheCommandNamesIt() {
        show(home(online.copy(sections = null, problem = ListProblem.NoCommand)))
        seen("The agent command was not found")
        ui = home(online.copy(problem = ListProblem.CommandFailed(2, "no such option")))
        seen("(code 2): no such option")
    }

    @Test
    fun trustNeedsATap() {
        val verify = Blocker.VerifyIdentity("SHA256:abc", "ssh-keygen -lf file")
        show(home(online.copy(sections = null, connection = ConnectionUi.Stopped, blocker = verify)))
        seen("SHA256:abc")
        assertEquals(emptyList<String>(), events)
        compose.onNodeWithText("Trust and connect").performClick()
        assertEquals(listOf("trust"), events)
    }

    @Test
    fun aChangedIdentityOffersNoWayToGoOn() {
        val changed = Blocker.IdentityChanged("SHA256:old", "SHA256:new")
        show(home(online.copy(sections = null, connection = ConnectionUi.Stopped, blocker = changed)))
        seen("SHA256:old")
        seen("SHA256:new")
        absent("Trust and connect")
        absent("Retry")
        absent("connect anyway")
    }

    @Test
    fun theInstallCommandCanBeCopiedAndShared() {
        val stopped = online.copy(sections = null, connection = ConnectionUi.Stopped, blocker = Blocker.AllowPhone(1))
        show(home(stopped))
        absent("still does not accept")
        compose.onNodeWithText("Copy").performClick()
        compose.onNodeWithText("Share").performClick()
        compose.onNodeWithText("I ran it, connect").performClick()
        assertEquals(listOf("copy install command", "share install command", "refresh"), events)
        ui = home(stopped.copy(blocker = Blocker.AllowPhone(2)))
        seen("still does not accept")
    }

    @Test
    fun removingAComputerAsksFirst() {
        show(home(online))
        compose.onNodeWithContentDescription("Computers").performClick()
        compose.onNodeWithContentDescription("Remove").performClick()
        assertEquals(emptyList<String>(), events)
        compose.onNodeWithText("Remove from this phone").performClick()
        assertEquals(listOf("remove Studio"), events)
    }

    @Test
    fun theSecondPaneAppearsAt840Dp() {
        show(home(online), DpSize(839.dp, 600.dp))
        absent("The list updates by itself")
        // One more than the limit: the simulated density rounds 840 dp to a fraction below it.
        size = DpSize(841.dp, 600.dp)
        seen("The list updates by itself")
        seen("Long job")
    }

    @Test
    fun whatIsOpenStaysOpenWhenTheWindowChanges() {
        show(home(online))
        compose.onNodeWithContentDescription("Computers").performClick()
        seen("key line")
        size = TABLET
        seen("key line")
        seen("Long job")
        size = PHONE
        seen("key line")
    }

    @Test
    fun nothingLiesAcrossAFold() {
        show(home(online), DpSize(700.dp, 600.dp), hinge = 340.dp..360.dp)
        assertTrue(edgesOf("Long job").endInclusive <= 340.dp)
        assertTrue(edgesOf("The list updates").start >= 360.dp)
    }

    private companion object {
        val PHONE = DpSize(360.dp, 640.dp)
        val TABLET = DpSize(1280.dp, 800.dp)
    }
}
