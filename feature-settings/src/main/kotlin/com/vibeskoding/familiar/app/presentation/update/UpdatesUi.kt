package com.vibeskoding.familiar.app.presentation.update

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.app.presentation.about.AppVersion
import com.vibeskoding.familiar.core.update.BlockedVersion
import com.vibeskoding.familiar.core.update.UpdateManifest
import com.vibeskoding.familiar.core.update.UpdateState

/** What keeps a verified update from being installed now. */
enum class InstallHold {
    /** Android does not let Familiar install apps yet (US-074). */
    NotAllowed,

    /** A card needs an answer (US-075.2). */
    OpenCard,

    /** A message is written but not sent (US-075.2). */
    UnsentDraft,
}

/** "What's new" of the running version; the text comes from its signed manifest. */
@Immutable
data class ReleaseNotes(val versionName: String, val text: String)

/** The updates as the screens show them. */
@Immutable
data class UpdatesUi(
    val version: AppVersion,
    /** Null in a build that never looks for updates. */
    val live: LiveUpdates?,
)

/**
 * @property hold why a [UpdateState.Ready] update is not installed yet.
 * @property isWaiting the person asked for the install, and it starts when [hold] ends.
 * @property problem the entry about the running version when it is known to be bad.
 */
@Immutable
data class LiveUpdates(
    val state: UpdateState,
    val hold: InstallHold? = null,
    val isWaiting: Boolean = false,
    val problem: BlockedVersion? = null,
    val notes: ReleaseNotes? = null,
)

/** What the person can do next with a version that was found. */
@Immutable
sealed interface NextStep {
    val offer: UpdateManifest

    data class Download(override val offer: UpdateManifest) : NextStep

    /** [hold] is what the install waits for. */
    data class Install(override val offer: UpdateManifest, val hold: InstallHold?) : NextStep
}

/** The one line about updates over the app, or null when there is nothing the person has to know. */
@Immutable
sealed interface UpdateNotice {
    /** The running version is known to be bad (US-077); only a [mayDismiss] one can be put away. */
    data class KnownProblem(val mayDismiss: Boolean, val next: NextStep?) : UpdateNotice

    /** A version waits for the person: for a metered network (US-073.2) or for the install (US-075.1). */
    data class Offer(val next: NextStep) : UpdateNotice

    /** The app was just updated (US-075.3). */
    data class Updated(val notes: ReleaseNotes) : UpdateNotice
}

internal fun LiveUpdates.nextStep(): NextStep? = when (state) {
    UpdateState.Idle,
    is UpdateState.NothingNew,
    is UpdateState.Checking,
    is UpdateState.Downloading,
    is UpdateState.Installing,
    -> null

    is UpdateState.Available -> NextStep.Download(state.offer.manifest)

    is UpdateState.Failed -> NextStep.Download(state.offer.manifest)

    is UpdateState.Ready -> NextStep.Install(state.offer.manifest, hold)
}

/** What to say over the app. A known problem comes first; neither a wait nor a finished update hides it. */
internal fun noticeOf(updates: LiveUpdates, isJustUpdated: Boolean): UpdateNotice? {
    val problem = updates.problem
    // A failed try says why in the settings; over the app it would come back after every check.
    val next = updates.nextStep()
    return when {
        problem != null -> UpdateNotice.KnownProblem(mayDismiss = !problem.security, next)
        next != null && updates.state !is UpdateState.Failed -> UpdateNotice.Offer(next)
        isJustUpdated && updates.notes != null -> UpdateNotice.Updated(updates.notes)
        else -> null
    }
}
