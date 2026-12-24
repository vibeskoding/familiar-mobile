package com.vibeskoding.familiar.app.ui.computers

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.computers.R
import com.vibeskoding.familiar.core.computer.CheckNote
import com.vibeskoding.familiar.core.computer.CheckProblem
import com.vibeskoding.familiar.core.computer.CheckState
import com.vibeskoding.familiar.core.computer.SHIPPED_RANGE
import com.vibeskoding.familiar.core.computer.VersionVerdict
import com.vibeskoding.familiar.core.computer.VersionedFeature

/** What an opened row adds to its summary; empty when the summary says it all. */
@Composable
internal fun detailOf(state: CheckState): List<String> = when (state) {
    CheckState.Waiting, CheckState.Skipped, is CheckState.Passed -> emptyList()
    is CheckState.Warned -> warningOf(state.note)
    is CheckState.Failed -> fixOf(state.problem)
}

@Composable
private fun warningOf(note: CheckNote): List<String> = when (note) {
    is CheckNote.Version -> {
        val outside = when (note.verdict) {
            is VersionVerdict.Newer ->
                stringResource(R.string.computers_check_newer_explained, SHIPPED_RANGE.lastTested.toString())

            VersionVerdict.Unknown -> stringResource(R.string.computers_check_unknown_explained)

            is VersionVerdict.BelowFloor, is VersionVerdict.Tested -> null
        }
        listOfNotNull(outside, offUntilUpdate(note.featuresOff))
    }

    is CheckNote.Mode -> listOf(stringResource(R.string.computers_check_rarely_explained, note.mode.orEmpty()))

    CheckNote.None, is CheckNote.Place, is CheckNote.PlaceFound -> emptyList()
}

/** Only what is off is named; with nothing off the line is left out (US-012.5). */
@Composable
private fun offUntilUpdate(off: Set<VersionedFeature>): String? {
    if (off.isEmpty()) return null
    val names = off.sorted().map { featureOf(it) }
    return stringResource(R.string.computers_check_off_until_update, names.joinToString())
}

@Composable
private fun featureOf(feature: VersionedFeature): String = stringResource(
    when (feature) {
        VersionedFeature.ModeSwitch -> R.string.computers_check_feature_mode
        VersionedFeature.Rewind -> R.string.computers_check_feature_rewind
        VersionedFeature.Fork -> R.string.computers_check_feature_fork
        VersionedFeature.StopAgent -> R.string.computers_check_feature_stop_agent
        VersionedFeature.StopTask -> R.string.computers_check_feature_stop_task
        VersionedFeature.SendToBackground -> R.string.computers_check_feature_background
        VersionedFeature.TakeBack -> R.string.computers_check_feature_take_back
        VersionedFeature.Trust -> R.string.computers_check_feature_trust
        VersionedFeature.ShellMode -> R.string.computers_check_feature_shell
    },
)

@Composable
private fun fixOf(problem: CheckProblem): List<String> = when (problem) {
    is CheckProblem.NotReached -> emptyList()

    is CheckProblem.Command -> listOf(stringResource(R.string.computers_check_fix_command))

    is CheckProblem.TooOld -> listOfNotNull(

        stringResource(R.string.computers_check_fix_too_old),

        offUntilUpdate(problem.featuresOff),
    )

    is CheckProblem.Sessions -> listOf(stringResource(R.string.computers_check_terminal_only))

    is CheckProblem.Cards -> listOf(stringResource(R.string.computers_check_fix_cards))
}
