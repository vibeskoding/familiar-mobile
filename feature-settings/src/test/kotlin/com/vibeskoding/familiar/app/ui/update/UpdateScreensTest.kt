package com.vibeskoding.familiar.app.ui.update

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.presentation.about.AppVersion
import com.vibeskoding.familiar.app.presentation.update.InstallHold
import com.vibeskoding.familiar.app.presentation.update.LiveUpdates
import com.vibeskoding.familiar.app.presentation.update.NextStep
import com.vibeskoding.familiar.app.presentation.update.ReleaseNotes
import com.vibeskoding.familiar.app.presentation.update.UpdateNotice
import com.vibeskoding.familiar.app.presentation.update.UpdatesUi
import com.vibeskoding.familiar.app.presentation.update.sampleManifest
import com.vibeskoding.familiar.app.presentation.update.sampleOffer
import com.vibeskoding.familiar.core.update.NoUpdate
import com.vibeskoding.familiar.core.update.UpdateFailure
import com.vibeskoding.familiar.core.update.UpdateState
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp")
class UpdateScreensTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()
    private val actions = UpdateActions(
        check = { events += "check" },
        download = { events += "download" },
        install = { events += "install" },
        openPermissionPage = { events += "permission page" },
        recheckPermission = {},
    )
    private val ready = UpdateState.Ready(sampleOffer)

    private fun rows(live: LiveUpdates?, isCheckOn: Boolean = true) = compose.setContent {
        FamiliarTheme { UpdateRows(UpdatesUi(AppVersion("1.0", 10), live), isCheckOn, actions) }
    }

    private fun bar(notice: UpdateNotice) = compose.setContent {
        FamiliarTheme { UpdateNoticeBar(notice, actions, onDismiss = { events += "dismiss" }) }
    }

    private fun tap(text: String) = compose.onNodeWithText(text).performClick()

    private fun seen(text: String) = compose.onNodeWithText(text, substring = true).assertIsDisplayed()

    @Test
    fun aBuildWithoutUpdatesSaysSoAndHasNoControls() {
        rows(live = null)
        seen("Version 1.0 (build 10)")
        seen("Updates are off in this build")
        compose.onNodeWithText("Check now").assertDoesNotExist()
    }

    @Test
    fun checkNowNeedsTheSettingAndRestsWhileItRuns() {
        rows(LiveUpdates(UpdateState.Idle))
        compose.onNodeWithText("Check now").assertIsEnabled().performClick()
        assertEquals(listOf("check"), events)
    }

    @Test
    fun checkNowIsOffWithTheSetting() {
        rows(LiveUpdates(UpdateState.Idle), isCheckOn = false)
        compose.onNodeWithText("Check now").assertIsNotEnabled()
    }

    @Test
    fun aFoundVersionStatesItsSizeAndDownloads() {
        rows(LiveUpdates(UpdateState.Available(sampleOffer.copy(stale = true))))
        seen("Version 1.1 is available")
        seen("past its date")
        compose.onNodeWithText("Download now", substring = true).performClick()
        assertEquals(listOf("download"), events)
    }

    @Test
    fun aDownloadShowsHowFarItIs() {
        rows(LiveUpdates(UpdateState.Downloading(sampleOffer, receivedBytes = 1_000_000)))
        seen("50%")
        compose.onNodeWithText("Check now").assertIsNotEnabled()
    }

    @Test
    fun aReadyUpdateSaysWhatHappensAndInstalls() {
        rows(LiveUpdates(ready, InstallHold.OpenCard))
        seen("Sessions on your computers keep running")
        tap("Install")
        assertEquals(listOf("install"), events)
    }

    @Test
    fun anInstallThatWaitsSaysWhy() {
        rows(LiveUpdates(ready, InstallHold.UnsentDraft, isWaiting = true))
        seen("a message that is not sent")
    }

    @Test
    fun theFirstInstallExplainsAndroidsPageBeforeItOpens() {
        rows(LiveUpdates(ready, InstallHold.NotAllowed))
        seen("allow installs to finish")
        tap("Allow installs")
        seen("Android asks once")
        tap("Cancel")
        assertEquals(emptyList(), events)
        tap("Allow installs")
        tap("Open the setting")
        assertEquals(listOf("permission page"), events)
    }

    @Test
    fun aFullPhoneNamesTheSpaceThatIsNeeded() {
        rows(LiveUpdates(UpdateState.Failed(sampleOffer, UpdateFailure.NoSpace)))
        seen("Not enough space (")
        seen("needed)")
    }

    @Test
    fun theNotesOfTheRunningVersionOpenOnATap() {
        rows(LiveUpdates(UpdateState.Idle, notes = ReleaseNotes("1.0", "Baris satu")))
        compose.onNodeWithText("Baris satu").assertDoesNotExist()
        tap("What’s new in 1.0")
        seen("Baris satu")
    }

    @Test
    fun aSecurityProblemCannotBePutAwayAndItsWayOutAsksFirst() {
        bar(UpdateNotice.KnownProblem(mayDismiss = false, NextStep.Download(sampleManifest())))
        seen("This version of Familiar has a known problem")
        compose.onNodeWithContentDescription("Dismiss").assertDoesNotExist()
        tap("Update now")
        seen("on any network")
        assertEquals(emptyList(), events)
        tap("Cancel")
        assertEquals(emptyList(), events)
        tap("Update now")
        compose.onAllNodesWithText("Update now").onLast().performClick()
        assertEquals(listOf("download"), events)
    }

    @Test
    fun aMildProblemWithoutANewVersionOnlyCloses() {
        bar(UpdateNotice.KnownProblem(mayDismiss = true, next = null))
        compose.onNodeWithText("Update now").assertDoesNotExist()
        compose.onNodeWithContentDescription("Dismiss").performClick()
        assertEquals(listOf("dismiss"), events)
    }

    @Test
    fun afterAnUpdateTheNotesAreReadOnce() {
        bar(UpdateNotice.Updated(ReleaseNotes("1.1", "Baris satu\nBaris dua")))
        seen("Updated to version 1.1")
        tap("What’s new")
        seen("Baris dua")
        tap("Done")
        assertEquals(listOf("dismiss"), events)
    }

    @Test
    fun everyReasonAndFailureHasItsOwnWords() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val reasons = NoUpdate.entries.map { context.getString(reasonOf(it)) }
        val failures = UpdateFailure.entries.map { context.getString(failureOf(it), "2 MB") }
        assertEquals(reasons.size, reasons.toSet().size)
        assertEquals(failures.size, failures.toSet().size)
        assertTrue(InstallHold.entries.all { context.getString(holdText(it)).isNotBlank() })
    }
}
