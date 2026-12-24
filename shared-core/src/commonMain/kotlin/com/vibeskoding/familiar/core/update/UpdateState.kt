package com.vibeskoding.familiar.core.update

import com.vibeskoding.familiar.core.fsm.FsmState
import com.vibeskoding.familiar.core.fsm.Transition

/** Why a download or an install ended without the new version. The running version keeps working. */
public enum class UpdateFailure {
    /** The phone has no room for the file. */
    NoSpace,

    /** The connection ended; the next try goes on where this one stopped. */
    Interrupted,

    /** The file is not the one the manifest describes. */
    WrongFile,

    /** The file is signed by somebody else. */
    WrongSigner,

    /** Android does not let Familiar install apps yet. */
    NotAllowed,

    /** Android or a protection on the phone refused the install. */
    Blocked,

    /** The file does not fit the installed app. */
    Conflict,

    /** The file does not run on this phone. */
    Incompatible,

    /** The person closed Android's question. */
    Cancelled,

    /** Android gave no reason. */
    Unknown,
}

/** Where the update is. A process that starts again begins at [Idle] and finds the rest out by a check. */
public sealed interface UpdateState : FsmState {
    /** Nothing was asked yet. */
    public data object Idle : UpdateState

    /** The manifests are being read. [before] comes back when they cannot be. */
    public data class Checking(val before: UpdateState) : UpdateState

    public data class NothingNew(val reason: NoUpdate) : UpdateState

    /** A new version that is not on the phone yet; it waits for Wi-Fi or for the person. */
    public data class Available(val offer: UpdateOffer.Available) : UpdateState

    public data class Downloading(val offer: UpdateOffer.Available, val receivedBytes: Long) : UpdateState

    /** On the phone and verified. */
    public data class Ready(val offer: UpdateOffer.Available) : UpdateState

    /** Handed to Android, which may ask the person once. */
    public data class Installing(val offer: UpdateOffer.Available) : UpdateState

    public data class Failed(val offer: UpdateOffer.Available, val failure: UpdateFailure) : UpdateState
}

/** What can happen to an update. */
public sealed interface UpdateEvent {
    public data object CheckStarted : UpdateEvent

    public data class Decided(val offer: UpdateOffer) : UpdateEvent

    public data object DownloadStarted : UpdateEvent

    public data class Received(val bytes: Long) : UpdateEvent

    public data object Verified : UpdateEvent

    public data object InstallStarted : UpdateEvent

    public data class Failed(val failure: UpdateFailure) : UpdateEvent

    /** The work was stopped from outside, for example because Android ended the job. */
    public data object Stopped : UpdateEvent
}

/** The one table of the update. An event that does not fit the state changes nothing. */
public object UpdateTransition : Transition<UpdateState, UpdateEvent> {
    override fun next(state: UpdateState, event: UpdateEvent): UpdateState = when (state) {
        UpdateState.Idle,
        is UpdateState.NothingNew,
        -> if (event == UpdateEvent.CheckStarted) UpdateState.Checking(state) else state

        is UpdateState.Checking -> fromChecking(state, event)

        is UpdateState.Available -> fromWaiting(state, state.offer, event)

        is UpdateState.Failed -> fromWaiting(state, state.offer, event)

        is UpdateState.Ready -> fromReady(state, event)

        is UpdateState.Downloading -> fromDownloading(state, event)

        is UpdateState.Installing -> if (event is UpdateEvent.Failed) {
            UpdateState.Failed(state.offer, event.failure)
        } else {
            state
        }
    }

    private fun fromChecking(state: UpdateState.Checking, event: UpdateEvent): UpdateState = when (event) {
        is UpdateEvent.Decided -> decided(state.before, event.offer)

        UpdateEvent.Stopped -> state.before

        UpdateEvent.CheckStarted,
        UpdateEvent.DownloadStarted,
        is UpdateEvent.Received,
        UpdateEvent.Verified,
        UpdateEvent.InstallStarted,
        is UpdateEvent.Failed,
        -> state
    }

    private fun decided(before: UpdateState, offer: UpdateOffer): UpdateState = when (offer) {
        is UpdateOffer.Available -> UpdateState.Available(offer)

        is UpdateOffer.None -> when (offer.reason) {
            NoUpdate.NotVerified -> unread(before)

            NoUpdate.UpToDate,
            NoUpdate.NotForThisApp,
            NoUpdate.Replayed,
            NoUpdate.ClockWrong,
            NoUpdate.Halted,
            NoUpdate.ReleaseBlocked,
            NoUpdate.PhoneTooOld,
            -> UpdateState.NothingNew(offer.reason)
        }
    }

    /** No manifest could be read, for example without a network: a version that was found before stays found. */
    private fun unread(before: UpdateState): UpdateState = when (before) {
        UpdateState.Idle,
        is UpdateState.NothingNew,
        -> UpdateState.NothingNew(NoUpdate.NotVerified)

        is UpdateState.Available,
        is UpdateState.Checking,
        is UpdateState.Downloading,
        is UpdateState.Failed,
        is UpdateState.Installing,
        is UpdateState.Ready,
        -> before
    }

    private fun fromWaiting(state: UpdateState, offer: UpdateOffer.Available, event: UpdateEvent): UpdateState =
        when (event) {
            UpdateEvent.CheckStarted -> UpdateState.Checking(state)

            UpdateEvent.DownloadStarted -> UpdateState.Downloading(offer, receivedBytes = 0)

            is UpdateEvent.Decided,
            is UpdateEvent.Received,
            UpdateEvent.Verified,
            UpdateEvent.InstallStarted,
            is UpdateEvent.Failed,
            UpdateEvent.Stopped,
            -> state
        }

    private fun fromReady(state: UpdateState.Ready, event: UpdateEvent): UpdateState = when (event) {
        UpdateEvent.CheckStarted -> UpdateState.Checking(state)

        UpdateEvent.InstallStarted -> UpdateState.Installing(state.offer)

        is UpdateEvent.Decided,
        UpdateEvent.DownloadStarted,
        is UpdateEvent.Received,
        UpdateEvent.Verified,
        is UpdateEvent.Failed,
        UpdateEvent.Stopped,
        -> state
    }

    private fun fromDownloading(state: UpdateState.Downloading, event: UpdateEvent): UpdateState = when (event) {
        is UpdateEvent.Received -> state.copy(receivedBytes = event.bytes)

        UpdateEvent.Verified -> UpdateState.Ready(state.offer)

        is UpdateEvent.Failed -> UpdateState.Failed(state.offer, event.failure)

        UpdateEvent.Stopped -> UpdateState.Available(state.offer)

        UpdateEvent.CheckStarted,
        is UpdateEvent.Decided,
        UpdateEvent.DownloadStarted,
        UpdateEvent.InstallStarted,
        -> state
    }
}
