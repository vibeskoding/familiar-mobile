package com.vibeskoding.familiar.app.presentation.update

import com.vibeskoding.familiar.app.presentation.about.AppVersion
import com.vibeskoding.familiar.core.approval.DecisionKind
import com.vibeskoding.familiar.core.approval.PendingDecision
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.update.BlockedVersion
import com.vibeskoding.familiar.core.update.NoUpdate
import com.vibeskoding.familiar.core.update.UpdateFailure
import com.vibeskoding.familiar.core.update.UpdateManifest
import com.vibeskoding.familiar.core.update.UpdateState
import com.vibeskoding.familiar.host.data.PhoneNamespaces
import com.vibeskoding.familiar.host.fake.FakeApprovalDesk
import com.vibeskoding.familiar.host.fake.InMemoryPhoneState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class UpdatesModelTest {
    private val phoneState = InMemoryPhoneState()
    private val desk = FakeApprovalDesk()
    private val updates = FakeUpdates()
    private var isAllowed = true
    private var kept: UpdateManifest? = null

    private val session = SessionRef(1, assertNotNull(SessionId.parse("s-1").getOrNull()))
    private val card = PendingDecision("d-1", session, DecisionKind.entries.first(), "Run", receivedAtMillis = 0)
    private val ready = UpdateState.Ready(sampleOffer)

    /** A new model is a new process: it shares only what the phone stores. */
    private fun model(build: Long = 10) = UpdatesModel(
        updates,
        InstalledVersion(AppVersion("1.0", build), phoneState) { kept },
        UnfinishedWork(desk, phoneState),
    ) { isAllowed }

    private suspend fun draft(text: String?) {
        phoneState.write(PhoneNamespaces.DRAFTS, mapOf("1/s-1" to text))
    }

    @Test
    fun aReadyUpdateIsInstalledWithOneTapWhenNothingIsUnfinished() = runTest {
        updates.state.value = ready
        val model = model()
        assertEquals(UpdateNotice.Offer(NextStep.Install(sampleOffer.manifest, hold = null)), model.notice.first())
        model.install()
        assertEquals(listOf("install"), updates.asked)
    }

    @Test
    fun anInstallWaitsForTheCardAndTheDraftAndThenGoesOnByItself() = runTest {
        updates.state.value = ready
        desk.current.value = listOf(card)
        draft("half a message")
        val model = model()
        val install = launch { model.install() }
        runCurrent()
        assertEquals(LiveUpdates(ready, InstallHold.OpenCard, isWaiting = true), model.live.first())
        desk.current.value = emptyList()
        runCurrent()
        assertEquals(InstallHold.UnsentDraft, model.live.first().hold)
        assertEquals(emptyList(), updates.asked)
        draft(null)
        install.join()
        assertEquals(listOf("install"), updates.asked)
        assertEquals(false, model.live.first().isWaiting)
    }

    @Test
    fun aDraftOfSpacesIsNothingUnfinished() = runTest {
        draft(" \n\t")
        assertNull(UnfinishedWork(desk, phoneState).hold.first())
        draft("\u200Fx")
        assertEquals(InstallHold.UnsentDraft, UnfinishedWork(desk, phoneState).hold.first())
    }

    @Test
    fun withoutThePermissionNothingIsInstalledUntilThePersonComesBackWithIt() = runTest {
        updates.state.value = ready
        isAllowed = false
        val model = model()
        model.install()
        assertEquals(InstallHold.NotAllowed, model.live.first().hold)
        assertEquals(emptyList(), updates.asked)
        isAllowed = true
        model.recheckPermission()
        assertNull(model.live.first().hold)
        model.install()
        assertEquals(listOf("install"), updates.asked)
    }

    @Test
    fun onlyAnUpdateThatIsReadyHasAReasonToWait() = runTest {
        isAllowed = false
        updates.state.value = UpdateState.Available(sampleOffer)
        assertNull(model().live.first().hold)
    }

    @Test
    fun aKnownProblemComesFirstAndASecurityOneStays() = runTest {
        updates.state.value = ready
        updates.warning.value = BlockedVersion(10, security = false)
        val model = model()
        val mild = assertIs<UpdateNotice.KnownProblem>(model.notice.first())
        assertEquals(true, mild.mayDismiss)
        model.dismiss(mild)
        assertNull(model.notice.first())
        updates.warning.value = BlockedVersion(10, security = true)
        val severe = assertIs<UpdateNotice.KnownProblem>(model.notice.first())
        model.dismiss(severe)
        assertEquals(severe, model.notice.first())
    }

    @Test
    fun aLineThatWasPutAwayComesBackForANewerVersionOnly() = runTest {
        updates.state.value = UpdateState.Available(sampleOffer)
        val model = model()
        model.dismiss(assertNotNull(model.notice.first()))
        assertNull(model.notice.first())
        val newer = sampleOffer.copy(manifest = sampleManifest(versionCode = 12))
        updates.state.value = UpdateState.Available(newer)
        assertEquals(UpdateNotice.Offer(NextStep.Download(newer.manifest)), model.notice.first())
    }

    @Test
    fun nothingIsSaidOverTheAppWhileThereIsNothingToDo() = runTest {
        val model = model()
        val quiet = listOf(
            UpdateState.Idle,
            UpdateState.Checking(UpdateState.Idle),
            UpdateState.Downloading(sampleOffer, receivedBytes = 1),
            UpdateState.Installing(sampleOffer),
            UpdateState.Failed(sampleOffer, UpdateFailure.Cancelled),
        ) + NoUpdate.entries.map(UpdateState::NothingNew)
        quiet.forEach {
            updates.state.value = it
            assertNull(model.notice.first(), it.toString())
        }
    }

    @Test
    fun whatIsNewShowsOnceAfterAnUpdateAndNeverOnAFreshInstall() = runTest {
        kept = sampleManifest(versionCode = 10, notes = "Baris satu")
        assertNull(model(build = 10).notice.first())
        kept = sampleManifest(versionCode = 11, notes = "Baris dua")
        val updated = model(build = 11)
        val notice = assertIs<UpdateNotice.Updated>(updated.notice.first())
        assertEquals(ReleaseNotes("1.1", "Baris dua"), notice.notes)
        updated.dismiss(notice)
        assertNull(updated.notice.first())
        assertNull(model(build = 11).notice.first())
        assertEquals("Baris dua", model(build = 11).live.first().notes?.text)
    }

    @Test
    fun notesOfAnotherVersionOrWithoutTextAreNotShown() = runTest {
        kept = sampleManifest(versionCode = 11)
        assertNull(model(build = 10).live.first().notes)
        kept = sampleManifest(versionCode = 10, notes = " ")
        assertNull(model(build = 10).live.first().notes)
    }
}
