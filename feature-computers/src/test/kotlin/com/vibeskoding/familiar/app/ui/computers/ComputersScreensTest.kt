package com.vibeskoding.familiar.app.ui.computers

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.presentation.computers.ComputerDetailsUi
import com.vibeskoding.familiar.app.presentation.computers.ComputersState
import com.vibeskoding.familiar.app.presentation.computers.ComputersUi
import com.vibeskoding.familiar.app.presentation.computers.ConnectionBlocker
import com.vibeskoding.familiar.app.presentation.computers.FailedAttempt
import com.vibeskoding.familiar.app.presentation.computers.HealthUi
import com.vibeskoding.familiar.app.presentation.computers.IdentityUi
import com.vibeskoding.familiar.app.presentation.computers.PasswordInstall
import com.vibeskoding.familiar.app.presentation.computers.PhoneKeyState
import com.vibeskoding.familiar.app.presentation.computers.SaveResult
import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.ComputerField
import com.vibeskoding.familiar.core.computer.FieldProblem
import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.core.connection.BackgroundStop
import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.connection.OfflineReason
import com.vibeskoding.familiar.core.connection.StopReason
import com.vibeskoding.familiar.host.computer.KeyReplacement
import com.vibeskoding.familiar.host.repository.RepositoryError
import com.vibeskoding.familiar.host.transport.HostKey
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

private val COMPACT = DpSize(360.dp, 640.dp)
private val EXPANDED = DpSize(1280.dp, 800.dp)

/** Every state of the computer screens, each at the smallest phone and at a tablet's width. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w1280dp-h800dp")
class ComputersScreensTest {
    @get:Rule
    val compose = createComposeRule()

    private val desk = Computer(1, "Desk", SshAddress("desk.lan", 22, "user"))
    private val oldKey = HostKey("ssh-ed25519", byteArrayOf(1))
    private val newKey = HostKey("ssh-ed25519", byteArrayOf(2))
    private val key = PhoneKeyState.Ready("key line", "install command")
    private val events = mutableListOf<String>()
    private val text = TextActions(copy = { events += "copy $it" }, share = { events += "share $it" })
    private val details = DetailsActions(
        leave = { events += "leave" },
        retry = { events += "retry" },
        trust = { events += "trust ${it.fingerprint}" },
        text = text,
    )

    private fun show(content: @Composable () -> Unit, check: () -> Unit) {
        var size by mutableStateOf(COMPACT)
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(size)) { FamiliarTheme { content() } }
        }
        listOf(COMPACT, EXPANDED).forEach {
            size = it
            compose.waitForIdle()
            check()
        }
    }

    private fun seen(text: String) =
        compose.onNodeWithText(text, substring = true).performScrollTo().assertIsDisplayed()

    private fun button(label: String) = compose.onNodeWithText(label).assertIsDisplayed()

    private fun absent(text: String) = compose.onAllNodesWithText(text, substring = true).assertCountEquals(0)

    private fun detailsOf(
        state: ConnectionState,
        failure: FailedAttempt? = null,
        blocker: ConnectionBlocker? = null,
    ): @Composable () -> Unit =
        { ComputerDetailsScreen(ComputerDetailsUi(desk, state, failure, blocker, key), notStored = false, details) }

    private fun list(
        computers: ComputersState,
        states: Map<Long, ConnectionState> = emptyMap(),
        health: HealthUi = HealthUi(),
    ): @Composable () -> Unit {
        val actions = ComputersActions(
            back = { events += "back" },
            add = { events += "add" },
            open = { events += "open ${it.label}" },
            remove = { events += "remove ${it.label}" },
            removeWithKey = { events += "remove with key ${it.label}" },
            putReportAway = { events += "read" },
            putStopAway = { events += "put away" },
            text = text,
        )
        return { ComputersScreen(ComputersUi(computers, states, key), health, actions) }
    }

    @Test
    fun theListNamesTheStateOfEachComputer() {
        val laptop = desk.copy(id = 2, label = "Laptop")
        val states = mapOf(1L to ConnectionState.Online(0), 2L to ConnectionState.Offline(OfflineReason.NoNetwork))
        show(list(ComputersState.Loaded(listOf(desk, laptop)), states)) {
            seen("Desk")
            seen("Connected")
            seen("No network")
            seen("key line")
        }
        compose.onNodeWithText("Laptop").performClick()
        assertEquals(listOf("open Laptop"), events)
    }

    @Test
    fun anEmptyListStillOffersToAddAComputer() = show(list(ComputersState.Loaded(emptyList()))) {
        compose.onNodeWithContentDescription("Add computer").assertIsDisplayed()
        absent("Remove")
    }

    @Test
    fun aStoreThatCannotBeOpenedIsSaid() =
        show(list(ComputersState.Unavailable(RepositoryError.Unavailable("newer")))) { seen("could not be opened") }

    @Test
    fun aBackgroundConnectionThatAndroidStoppedIsSaidUntilItIsPutAway() {
        val stop = BackgroundStop(0, 60_000, StopReason.System, 120_000)
        show(list(ComputersState.Loaded(listOf(desk)), health = HealthUi(listOf(stop), stop))) {
            seen("was stopped by Android at")
            seen("Stopped by Android")
        }
        compose.onNodeWithText("Got it").performScrollTo().performClick()
        assertEquals(listOf("put away"), events)
    }

    @Test
    fun anEndWithoutATimeIsSaidWithoutOne() {
        val stop = BackgroundStop(0, null, StopReason.Unknown, 120_000)
        show(list(ComputersState.Loaded(emptyList()), health = HealthUi(listOf(stop), stop))) {
            seen("was stopped by Android; notifications")
            seen("Android gives no reason")
        }
    }

    @Test
    fun aFailureOfTheAppIsNotBlamedOnAndroid() {
        val stop = BackgroundStop(0, 60_000, StopReason.Fault, 120_000)
        show(list(ComputersState.Loaded(emptyList()), health = HealthUi(listOf(stop), stop))) {
            seen("because the app failed")
            absent("by Android")
        }
    }

    @Test
    fun aHealthyConnectionShowsNoNotice() = show(list(ComputersState.Loaded(emptyList()))) {
        seen("Android has not stopped the background connection.")
        absent("Got it")
    }

    @Test
    fun removingAComputerAsksFirst() {
        show(list(ComputersState.Loaded(listOf(desk)))) { seen("Desk") }
        compose.onNode(hasContentDescription("Remove")).performClick()
        assertEquals(emptyList(), events)
        compose.onNodeWithText("Remove from this phone").performScrollTo().performClick()
        assertEquals(listOf("remove Desk"), events)
    }

    @Test
    fun trustNeedsATapAndHasNoFocus() {
        val ask = ConnectionBlocker.VerifyIdentity(HostKey("ssh-ed25519", byteArrayOf(1)), "SHA256:abc", "ssh-keygen x")
        show(detailsOf(ConnectionState.Offline(OfflineReason.IdentityNotTrusted), blocker = ask)) {
            seen("SHA256:abc")
            seen("ssh-keygen x")
            button("Trust and connect").assertIsNotFocused()
            button("Cancel").assertIsNotFocused()
        }
        assertEquals(emptyList(), events)
        compose.onNodeWithText("Trust and connect").performClick()
        assertEquals(listOf("trust SHA256:abc"), events)
    }

    @Test
    fun aChangedIdentityOffersNoWayToGoOn() {
        val changed = ConnectionBlocker.IdentityChanged(oldKey, newKey)
        show(detailsOf(ConnectionState.Offline(OfflineReason.IdentityNotTrusted), blocker = changed)) {
            seen(changed.pinnedFingerprint)
            seen(changed.offeredFingerprint)
            compose.onAllNodes(hasClickAction()).assertCountEquals(1)
        }
        compose.onNode(hasClickAction()).performClick()
        assertEquals(listOf("leave"), events)
    }

    @Test
    fun theSavedKeyIsReplacedOnlyAfterTwoConfirmations() {
        val changed = ConnectionBlocker.IdentityChanged(oldKey, newKey)
        val replaceable = details.copy(replaceKey = { events += "replace ${it.offeredFingerprint}" })
        val stopped = ConnectionState.Offline(OfflineReason.IdentityNotTrusted)
        val ui = ComputerDetailsUi(desk, stopped, null, changed, key)
        compose.setContent { FamiliarTheme { ComputerDetailsScreen(ui, notStored = false, replaceable) } }
        compose.onNodeWithText("How to replace the saved key").performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("How to replace the saved key").performClick()
        compose.onNodeWithText("They match").performClick()
        assertEquals(emptyList(), events)
        compose.onNodeWithText("Replace the saved key").performClick()
        assertEquals(listOf("replace ${changed.offeredFingerprint}"), events)
    }

    @Test
    fun aComputerIsRenamedInPlaceAndShowsItsSavedIdentity() {
        val named = details.copy(
            rename = { name ->
                events += "rename $name"
                SaveResult.LabelTaken
            },
        )
        val identity = IdentityUi("SHA256:saved", listOf(KeyReplacement(0, "SHA256:was", "SHA256:saved")))
        val ui = ComputerDetailsUi(desk, ConnectionState.Online(0), null, null, key, identity)
        compose.setContent { FamiliarTheme { ComputerDetailsScreen(ui, notStored = false, named) } }
        compose.onNodeWithText("Rename").performClick()
        compose.onNodeWithText("Save the name").performClick()
        compose.onNodeWithText("Name already used")
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("SHA256:saved").performScrollTo().assertIsDisplayed()
        seen("Old SHA256:was")
        assertEquals(listOf("rename Desk"), events)
    }

    @Test
    fun theInstallCommandCanBeCopiedAndSharedAndTriedAgain() {
        val refused = ConnectionState.Offline(OfflineReason.SignInRefused)
        show(detailsOf(refused, blocker = ConnectionBlocker.AllowPhone)) {
            seen("install command")
            absent("still does not accept")
        }
        compose.onNodeWithText("Copy").performScrollTo().performClick()
        compose.onNodeWithText("Share").performScrollTo().performClick()
        compose.onNodeWithText("I ran it, connect").performClick()
        assertEquals(listOf("copy install command", "share install command", "retry"), events)
        seen("still does not accept")
    }

    @Test
    fun aServerThatIsTooOldNamesWhatItOffers() {
        val tooOld = ConnectionBlocker.OutdatedServer("ssh-rsa")
        show(detailsOf(ConnectionState.Offline(OfflineReason.Incompatible), blocker = tooOld)) {
            seen("ssh-rsa")
            button("Retry now")
        }
    }

    @Test
    fun aMissingPhoneKeyIsSaid() =
        show(detailsOf(ConnectionState.Offline(OfflineReason.SignInRefused), null, ConnectionBlocker.NoPhoneKey)) {
            seen("could not create or use its key")
        }

    @Test
    fun theVpnHintComesWithTheThirdFailure() {
        var attempt by mutableStateOf(2)
        show({ detailsOf(ConnectionState.Reconnecting(attempt, 0), FailedAttempt.TimedOut)() }) {
            seen("attempt 2")
            seen("did not answer")
            absent("VPN on?")
        }
        attempt = 3
        compose.waitForIdle()
        seen("Is your VPN on?")
    }

    @Test
    fun aLiveConnectionOffersToGoOn() {
        show(detailsOf(ConnectionState.Online(0))) {
            seen("Connected")
            absent("Retry now")
        }
        compose.onNodeWithText("Done").performClick()
        assertEquals(listOf("leave"), events)
    }

    @Test
    fun withoutANetworkThePhoneSaysThatItWaits() =
        show(detailsOf(ConnectionState.Offline(OfflineReason.NoNetwork), FailedAttempt.NoRoute)) {
            seen("connects again as soon as there is one")
            absent("Check Wi-Fi")
        }

    @Test
    fun theFormSaysWhatIsWrongAndOpensWhatItSaved() {
        var answer: SaveResult = SaveResult.Invalid(mapOf(ComputerField.Port to FieldProblem.NotAPort))
        val form = AddComputerActions(save = { answer }, saved = { events += "saved ${it.label}" }, cancel = {})
        show({ AddComputerScreen(form) }) {
            button("Save and connect")
        }
        compose.onNodeWithText("Save and connect").performClick()
        seen("65535")
        assertEquals(emptyList(), events)
        answer = SaveResult.Saved(desk)
        compose.onNodeWithText("Save and connect").performClick()
        compose.waitForIdle()
        assertEquals(listOf("saved Desk"), events)
    }

    @Test
    fun theKeyLineCanBeLimitedToTheNetworksOfThePhone() {
        val refused = ConnectionState.Offline(OfflineReason.SignInRefused)
        val ready = PhoneKeyState.Ready("restrict,pty t AAAA familiar@p 2026-12-24", "install command")
        val ui = ComputerDetailsUi(desk, refused, null, ConnectionBlocker.AllowPhone, ready)
        val there = ui.copy(networks = listOf("192.168.1.0/24"))
        compose.setContent { FamiliarTheme { ComputerDetailsScreen(there, notStored = false, details) } }
        absent("from=")
        compose.onNodeWithText("Limit to my networks").performScrollTo().performClick()
        seen("Only Tailscale and 192.168.1.0/24 will get in.")
        seen("""from=\"100.64.0.0/10,192.168.1.0/24\"""")
        compose.onNodeWithText("Limit to my networks").performScrollTo().performClick()
        absent("from=")
    }

    @Test
    fun thePasswordIsTypedOnceAndLeavesTheFieldEmpty() {
        val refused = ConnectionState.Offline(OfflineReason.SignInRefused)
        val password = details.copy(
            installWithPassword = { typed, line -> events += "${typed.concatToString()} $line" },
        )
        var ui by mutableStateOf(ComputerDetailsUi(desk, refused, null, ConnectionBlocker.AllowPhone, key))
        compose.setContent { FamiliarTheme { ComputerDetailsScreen(ui, false, password) } }
        compose.onNodeWithContentDescription("Password of user").performScrollTo().performTextInput("secret")
        compose.onNodeWithText("Sign in and add the key").performScrollTo().performClick()
        compose.onNodeWithText("Sign in and add the key").performClick()
        assertEquals(listOf("secret key line"), events, "the field is empty after the first press")
        ui = ui.copy(password = PasswordInstall.Refused(2))
        seen("Password not accepted (try 2)")
        seen("install command")
        ui = ui.copy(password = PasswordInstall.Off)
        seen("Password sign-in is turned off on this computer")
        absent("Sign in and add the key")
    }

    @Test
    fun aConnectedComputerOffersToTakeTheKeyWithIt() {
        val states = mapOf(1L to ConnectionState.Online(0))
        val screen = list(ComputersState.Loaded(listOf(desk)), states)
        compose.setContent { FamiliarTheme { screen() } }
        compose.onNodeWithContentDescription("Remove").performClick()
        seen("Also remove this phone's key from the computer")
        compose.onNodeWithText("Remove from this phone").performScrollTo().performClick()
        compose.onNodeWithText("Also remove this phone's key from the computer").performScrollTo().performClick()
        compose.onNodeWithText("Remove from this phone").performScrollTo().performClick()
        assertEquals(listOf("remove with key Desk", "remove Desk"), events)
    }

    @Test
    fun aComputerThatIsNotConnectedShowsTheLineThatStays() {
        val screen = list(ComputersState.Loaded(listOf(desk)))
        compose.setContent { FamiliarTheme { screen() } }
        compose.onNodeWithContentDescription("Remove").performClick()
        seen("stays allowed on the computer")
        absent("Also remove")
        compose.onNodeWithText("Remove from this phone").performScrollTo().performClick()
        assertEquals(listOf("remove Desk"), events)
    }
}
