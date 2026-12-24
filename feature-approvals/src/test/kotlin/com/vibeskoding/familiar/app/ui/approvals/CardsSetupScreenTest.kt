package com.vibeskoding.familiar.app.ui.approvals

import android.Manifest
import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.presentation.approvals.BackupUi
import com.vibeskoding.familiar.app.presentation.approvals.CardsPageUi
import com.vibeskoding.familiar.app.presentation.approvals.CardsUi
import com.vibeskoding.familiar.app.presentation.approvals.ConsentUi
import com.vibeskoding.familiar.app.presentation.approvals.FileUi
import com.vibeskoding.familiar.app.presentation.approvals.FileUse
import com.vibeskoding.familiar.app.presentation.approvals.LineChange
import com.vibeskoding.familiar.app.presentation.approvals.PhoneUi
import com.vibeskoding.familiar.app.presentation.approvals.SettingsLine
import com.vibeskoding.familiar.app.presentation.approvals.SetupProblem
import com.vibeskoding.familiar.app.presentation.approvals.SetupStep
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

/** Every state of the setup page on a phone; [WideCardsSetupScreenTest] repeats them on a wide window. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w360dp-h780dp")
open class CardsSetupScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val done = mutableListOf<String>()
    private var ui by mutableStateOf(CardsPageUi())
    private val actions = SetupActions(
        onBack = { done += "back" },
        onLook = { done += "look" },
        onPrepare = { done += "prepare" },
        onConfirm = { phones -> done += "confirm ${phones.map { it.name }}" },
        consent = ConsentActions(
            onInstall = { seen, confirmed -> done += "install ${seen == CONSENT} $confirmed" },
            onDecline = { done += "decline" },
            onClose = { done += "close" },
        ),
        installed = InstalledActions(
            removal = RemovalActions(
                onAsk = { done += "ask removal" },
                onRemove = { done += "remove" },
                onRestore = { done += "restore" },
                onClose = { done += "close" },
                timeOf = { "time $it" },
            ),
            newKey = NewKeyActions(
                onAsk = { done += "ask key" },
                onRenew = { done += "renew" },
                onClose = { done += "close" },
            ),
        ),
    )

    @Before
    fun grantOverlayPermission() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>())
            .grantPermissions(Manifest.permission.HIDE_OVERLAY_WINDOWS)
    }

    private fun show(cards: CardsUi, step: SetupStep = SetupStep.Overview()) {
        ui = CardsPageUi(cards, step)
        if (!started) compose.setContent { FamiliarTheme { CardsSetupScreen(ui, actions) } }
        started = true
        compose.waitForIdle()
    }

    private var started = false

    private fun press(label: String) = compose.onNodeWithText(label).performClick()

    @Test
    fun aNewKeyIsMadeOnlyAfterTheQuestion() {
        show(CardsUi.On)
        press("Make a new approval key")
        assertEquals(listOf("ask key"), done)
        show(CardsUi.On, SetupStep.AskingNewKey)
        compose.onNodeWithText("Cards of every other computer stay off", substring = true).assertExists()
        press("Cancel")
        assertEquals(listOf("ask key", "close"), done)
    }

    @Test
    fun everyStateSaysWhatItIsAndOffersItsNextStep() {
        val states = listOf(
            Triple(CardsUi.NotChecked, "Not checked yet", "Try again" to "look"),
            Triple(CardsUi.Off(declined = false), "Not set up", "Set up cards" to "prepare"),
            Triple(CardsUi.Off(declined = true), "Cards off: answer in Terminal", "Set up cards" to "prepare"),
            Triple(CardsUi.On, "Cards are on", "Remove cards" to "ask removal"),
            Triple(CardsUi.Outdated, "Update available", "See the update" to "prepare"),
            Triple(CardsUi.AppTooOld, "Update the app", "Remove cards" to "ask removal"),
            Triple(CardsUi.Changed, "Familiar files on this computer changed", "Install again" to "prepare"),
        )
        states.forEach { (cards, title, next) ->
            done.clear()
            show(cards)
            compose.onNodeWithText(title).assertIsDisplayed()
            press(next.first)
            assertEquals(listOf(next.second), done, title)
        }
        compose.onNodeWithContentDescription("Back").performClick()
        assertEquals("back", done.last())
    }

    @Test
    fun onlyAnInstallThatIsNotThereCannotBeRemoved() {
        listOf(CardsUi.NotChecked, CardsUi.Off(declined = false)).forEach {
            show(it)
            compose.onNodeWithText("Remove cards").assertDoesNotExist()
        }
    }

    @Test
    fun theConsentNamesEverythingAndInstallsOnlyByItsButton() {
        show(CardsUi.Off(declined = false), SetupStep.Asking(CONSENT))
        listOf(
            "/home/me/.claude/settings.json",
            "− hooks.Stop: old",
            "+ hooks.Stop: new\\u202E",
            "= permissions.deny: kept",
            "The program that asks this phone:",
            "/home/me/.claude/familiar/hooks/x/familiar-hook",
            "If the settings file exists, the computer first saves a copy of it in /home/me/.claude/familiar/backup.",
        ).forEach { compose.onNodeWithText(it).performScrollTo().assertIsDisplayed() }
        compose.onNodeWithText("at most 10 minutes", substring = true).performScrollTo().assertIsDisplayed()
        assertEquals(emptyList(), done)
        press("Not now")
        compose.onNodeWithContentDescription("Back").performClick()
        press("Install")
        assertEquals(listOf("decline", "close", "install true []"), done)
    }

    @Test
    fun anotherPhoneKeepsAnsweringOnlyWhenItIsChecked() {
        show(CardsUi.Changed, SetupStep.Asking(CONSENT))
        compose.onNodeWithText("Tablet").performScrollTo().assertIsOff()
        compose.onNodeWithText("Unknown entry").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Tablet").performClick()
        press("Install")
        assertEquals(listOf("install true [SHA256:abc]"), done)
    }

    @Test
    fun aNewPhoneIsConfirmedOnlyWhenItIsOne() {
        show(CardsUi.NewPhones(listOf(TABLET)))
        compose.onNodeWithText("SHA256:abc").assertIsDisplayed()
        press("It is mine")
        press("Install again without it")
        assertEquals(listOf("confirm [Tablet]", "prepare"), done)
        show(CardsUi.NewPhones(listOf(TABLET, UNKNOWN)))
        compose.onNodeWithText("It is mine").assertDoesNotExist()
    }

    @Test
    fun aRemovalNamesBothFilesBeforeTheOldOneIsPutBack() {
        show(CardsUi.On, SetupStep.AskingRemoval(backup = null))
        compose.onNodeWithText("Remove cards and put the copy back").assertDoesNotExist()
        press("Cancel")
        press("Remove cards")
        val backup = BackupUi("settings.1.json", 5, "/home/me/.claude/settings.json", 7)
        show(CardsUi.On, SetupStep.AskingRemoval(backup))
        compose.onNodeWithText("/home/me/.claude/settings.json was last changed time 7.").assertExists()
        val saved = "The copy settings.1.json was saved time 5, before the cards were set up."
        compose.onNodeWithText(saved).assertExists()
        compose.onNodeWithText("Remove cards and put the copy back").performScrollTo().performClick()
        assertEquals(listOf("close", "remove", "restore"), done)
    }

    @Test
    fun whileTheComputerWorksNothingCanBePressed() {
        listOf(
            SetupStep.Reading to "Reading this computer…",
            SetupStep.Installing to "Installing…",
            SetupStep.Removing to "Removing…",
        ).forEach { (step, text) ->
            show(CardsUi.On, step)
            compose.onNodeWithText(text).assertIsDisplayed()
            compose.onNodeWithText("Remove cards").assertDoesNotExist()
        }
    }

    @Test
    fun everyProblemSaysWhatToDo() {
        val problems = listOf(
            SetupProblem.HooksDisabled to "Hooks are turned off on this computer",
            SetupProblem.Key to "This phone could not create its approval keys",
            SetupProblem.NotReached to "a step did not work there",
            SetupProblem.SettingsChanged to "Settings changed on the computer, try again",
            SetupProblem.SettingsUnreadable to "is not valid JSON",
            SetupProblem.ToolMissing("awk") to "The computer lacks awk",
            SetupProblem.UnsafeFolder("/tmp/\u202Ex") to """cannot be made private: /tmp/\u202Ex""",
            SetupProblem.TwoFolders("/a", "/b") to "two different settings folders: /a and /b",
        )
        problems.forEach { (problem, text) ->
            show(CardsUi.Off(declined = false), SetupStep.Overview(problem))
            compose.onNodeWithText(text, substring = true).assertIsDisplayed()
        }
        show(CardsUi.On, SetupStep.Overview(justInstalled = true))
        compose.onNodeWithText("Sessions that already run may need a restart", substring = true).assertIsDisplayed()
    }

    @Test
    fun theLineInAChatLeadsToThePageUnlessThePersonSaidNo() {
        var cards by mutableStateOf<CardsUi>(CardsUi.Off(declined = false))
        compose.setContent { FamiliarTheme { CardsNotice(cards, { done += "open" }) } }
        compose.onNodeWithText("Approval cards are not set up.").assertIsDisplayed()
        press("Open")
        listOf(CardsUi.Changed, CardsUi.NewPhones(listOf(TABLET)), CardsUi.Outdated, CardsUi.AppTooOld).forEach {
            cards = it
            compose.onNodeWithText("Open").assertIsDisplayed()
        }
        listOf(CardsUi.Off(declined = true), CardsUi.On, CardsUi.NotChecked).forEach {
            cards = it
            compose.onNodeWithText("Open").assertDoesNotExist()
        }
        assertEquals(listOf("open"), done)
    }

    private companion object {
        val TABLET = PhoneUi("Tablet", "SHA256:abc", known = true)
        val UNKNOWN = PhoneUi("", "cert-authority ssh-ed25519 AAAA", known = false)
        val CONSENT = ConsentUi(
            settingsPath = "/home/me/.claude/settings.json",
            lines = listOf(
                SettingsLine("hooks.Stop: old", LineChange.Removed),
                SettingsLine("hooks.Stop: new\u202E", LineChange.Added),
                SettingsLine("permissions.deny: kept", LineChange.Same),
            ),
            files = listOf(FileUi("/home/me/.claude/familiar/hooks/x/familiar-hook", FileUse.Hook)),
            backupFolder = "/home/me/.claude/familiar/backup",
            otherPhones = listOf(TABLET, UNKNOWN),
            waitMinutes = 10,
        )
    }
}

@Config(sdk = [36], qualifiers = "w1000dp-h700dp")
class WideCardsSetupScreenTest : CardsSetupScreenTest()
