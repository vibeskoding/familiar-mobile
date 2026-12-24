package com.vibeskoding.familiar.app.ui.update

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.presentation.update.InstallHold
import com.vibeskoding.familiar.app.presentation.update.LiveUpdates
import com.vibeskoding.familiar.app.presentation.update.NextStep
import com.vibeskoding.familiar.app.settings.R
import com.vibeskoding.familiar.core.format.formatBytes
import com.vibeskoding.familiar.core.update.NoUpdate
import com.vibeskoding.familiar.core.update.UpdateFailure
import com.vibeskoding.familiar.core.update.UpdateState

private const val PERCENT = 100

/** Where the update is, in one or two sentences. */
@Composable
internal fun statusOf(updates: LiveUpdates): String = when (val state = updates.state) {
    UpdateState.Idle -> stringResource(R.string.settings_update_idle)

    is UpdateState.Checking -> stringResource(R.string.settings_update_checking)

    is UpdateState.NothingNew -> stringResource(reasonOf(state.reason))

    is UpdateState.Available -> foundText(state)

    is UpdateState.Downloading -> stringResource(
        R.string.settings_update_downloading,
        state.offer.manifest.versionName,
        (state.receivedBytes * PERCENT / state.offer.manifest.file.sizeBytes).toInt(),
    )

    is UpdateState.Ready -> readyText(updates, state)

    is UpdateState.Installing -> stringResource(R.string.settings_update_installing, state.offer.manifest.versionName)

    is UpdateState.Failed -> failureText(state)
}

@Composable
private fun foundText(state: UpdateState.Available): String {
    val offer = state.offer.manifest
    val found =
        stringResource(R.string.settings_update_found, offer.versionName, formatBytes(offer.file.sizeBytes))
    return if (state.offer.stale) "$found ${stringResource(R.string.settings_update_stale)}" else found
}

@Composable
private fun readyText(updates: LiveUpdates, state: UpdateState.Ready): String {
    val hold = updates.hold
    return when {
        hold == InstallHold.NotAllowed -> stringResource(R.string.settings_update_not_allowed)
        hold != null && updates.isWaiting -> stringResource(holdText(hold))
        else -> stringResource(R.string.settings_update_ready, state.offer.manifest.versionName)
    }
}

@StringRes
internal fun holdText(hold: InstallHold): Int = when (hold) {
    InstallHold.NotAllowed -> R.string.settings_update_not_allowed
    InstallHold.OpenCard -> R.string.settings_update_hold_card
    InstallHold.UnsentDraft -> R.string.settings_update_hold_draft
}

/** The label of the one button of a step. */
@Composable
internal fun labelOf(next: NextStep): String = when (next) {
    is NextStep.Download ->
        stringResource(R.string.settings_update_download, formatBytes(next.offer.file.sizeBytes))

    is NextStep.Install -> stringResource(
        if (next.hold == InstallHold.NotAllowed) R.string.settings_update_allow else R.string.settings_update_install,
    )
}

@StringRes
internal fun reasonOf(reason: NoUpdate): Int = when (reason) {
    NoUpdate.UpToDate -> R.string.settings_update_none
    NoUpdate.NotVerified -> R.string.settings_update_not_verified
    NoUpdate.NotForThisApp -> R.string.settings_update_not_ours
    NoUpdate.Replayed -> R.string.settings_update_replayed
    NoUpdate.ClockWrong -> R.string.settings_update_clock
    NoUpdate.Halted -> R.string.settings_update_halted
    NoUpdate.ReleaseBlocked -> R.string.settings_update_release_blocked
    NoUpdate.PhoneTooOld -> R.string.settings_update_phone_old
}

@Composable
private fun failureText(state: UpdateState.Failed): String {
    val needed = formatBytes(state.offer.manifest.file.sizeBytes)
    return stringResource(failureOf(state.failure), needed)
}

/** A text may name the size of the file, which only [UpdateFailure.NoSpace] does. */
@StringRes
internal fun failureOf(failure: UpdateFailure): Int = when (failure) {
    UpdateFailure.NoSpace -> R.string.settings_update_no_space
    UpdateFailure.Interrupted -> R.string.settings_update_interrupted
    UpdateFailure.WrongFile -> R.string.settings_update_wrong_file
    UpdateFailure.WrongSigner -> R.string.settings_update_wrong_signer
    UpdateFailure.NotAllowed -> R.string.settings_update_not_allowed
    UpdateFailure.Blocked -> R.string.settings_update_blocked
    UpdateFailure.Conflict -> R.string.settings_update_conflict
    UpdateFailure.Incompatible -> R.string.settings_update_incompatible
    UpdateFailure.Cancelled -> R.string.settings_update_cancelled
    UpdateFailure.Unknown -> R.string.settings_update_unknown
}
