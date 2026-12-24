package com.vibeskoding.familiar.core.update

import kotlin.test.Test
import kotlin.test.assertEquals

class UpdateTransitionTest {
    private val offer = UpdateOffer.Available(manifest(11), stale = false)
    private val newer = UpdateOffer.Available(manifest(12), stale = false)
    private val unread = UpdateEvent.Decided(UpdateOffer.None(NoUpdate.NotVerified))

    private fun after(start: UpdateState, vararg events: UpdateEvent): UpdateState =
        events.fold(start) { state, event -> UpdateTransition.next(state, event) }

    @Test
    fun theWholeWayToTheInstall() {
        val installing = after(
            UpdateState.Idle,
            UpdateEvent.CheckStarted,
            UpdateEvent.Decided(offer),
            UpdateEvent.DownloadStarted,
            UpdateEvent.Received(5),
            UpdateEvent.Verified,
            UpdateEvent.InstallStarted,
        )
        assertEquals(UpdateState.Installing(offer), installing)
    }

    @Test
    fun aFileIsNeverInstalledBeforeItIsVerified() {
        val states = listOf(
            UpdateState.Idle,
            UpdateState.NothingNew(NoUpdate.UpToDate),
            UpdateState.Checking(UpdateState.Idle),
            UpdateState.Available(offer),
            UpdateState.Downloading(offer, 5),
            UpdateState.Failed(offer, UpdateFailure.WrongSigner),
        )
        states.forEach { assertEquals(it, after(it, UpdateEvent.InstallStarted), it.toString()) }
    }

    @Test
    fun onlyADownloadCanBecomeVerified() {
        val failed = UpdateState.Failed(offer, UpdateFailure.WrongFile)
        val states = listOf(UpdateState.Idle, UpdateState.Available(offer), failed)
        states.forEach { assertEquals(it, after(it, UpdateEvent.Verified), it.toString()) }
    }

    @Test
    fun aReadyUpdateIsWithdrawnWhenAManifestStopsIt() {
        val halted = UpdateEvent.Decided(UpdateOffer.None(NoUpdate.Halted))
        assertEquals(
            UpdateState.NothingNew(NoUpdate.Halted),
            after(UpdateState.Ready(offer), UpdateEvent.CheckStarted, halted),
        )
    }

    @Test
    fun aCheckThatReadsNothingKeepsWhatWasFound() {
        listOf(UpdateState.Ready(offer), UpdateState.Available(offer)).forEach {
            assertEquals(it, after(it, UpdateEvent.CheckStarted, unread))
            assertEquals(it, after(it, UpdateEvent.CheckStarted, UpdateEvent.Stopped))
        }
        assertEquals(
            UpdateState.NothingNew(NoUpdate.NotVerified),
            after(UpdateState.Idle, UpdateEvent.CheckStarted, unread),
        )
    }

    @Test
    fun aCheckDuringADownloadOrAnInstallChangesNothing() {
        listOf(UpdateState.Downloading(offer, 5), UpdateState.Installing(offer)).forEach {
            assertEquals(it, after(it, UpdateEvent.CheckStarted, UpdateEvent.Decided(newer)))
        }
    }

    @Test
    fun aStoppedDownloadCanStartAgain() {
        val stopped = after(UpdateState.Downloading(offer, 5), UpdateEvent.Stopped)
        assertEquals(UpdateState.Available(offer), stopped)
        assertEquals(UpdateState.Downloading(offer, 0), after(stopped, UpdateEvent.DownloadStarted))
    }

    @Test
    fun aFailureKeepsTheReasonAndTheOffer() {
        val failed = UpdateState.Failed(offer, UpdateFailure.Cancelled)
        assertEquals(failed, after(UpdateState.Installing(offer), UpdateEvent.Failed(UpdateFailure.Cancelled)))
        assertEquals(UpdateState.Available(newer), after(failed, UpdateEvent.CheckStarted, UpdateEvent.Decided(newer)))
    }
}
