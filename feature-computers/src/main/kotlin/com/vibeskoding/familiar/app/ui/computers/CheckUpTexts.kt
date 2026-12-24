package com.vibeskoding.familiar.app.ui.computers

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.computers.R
import com.vibeskoding.familiar.core.computer.BackgroundReason
import com.vibeskoding.familiar.core.computer.CardsFinding
import com.vibeskoding.familiar.core.computer.CheckNote
import com.vibeskoding.familiar.core.computer.CheckProblem
import com.vibeskoding.familiar.core.computer.CheckState
import com.vibeskoding.familiar.core.computer.CheckStep
import com.vibeskoding.familiar.core.computer.CommandFinding
import com.vibeskoding.familiar.core.computer.Reach
import com.vibeskoding.familiar.core.computer.SHIPPED_RANGE
import com.vibeskoding.familiar.core.computer.SessionsFinding
import com.vibeskoding.familiar.core.computer.VersionVerdict

@Composable
internal fun titleOf(step: CheckStep): String = stringResource(
    when (step) {
        CheckStep.Reachable -> R.string.computers_check_reachable
        CheckStep.SignIn -> R.string.computers_check_sign_in
        CheckStep.Shell -> R.string.computers_check_shell
        CheckStep.Command -> R.string.computers_check_command
        CheckStep.Version -> R.string.computers_check_version
        CheckStep.Sessions -> R.string.computers_check_sessions
        CheckStep.Cards -> R.string.computers_check_cards
        CheckStep.Permission -> R.string.computers_check_permission
    },
)

/** The second line of a row: what was found, in a few words. */
@Composable
internal fun summaryOf(state: CheckState): String = when (state) {
    CheckState.Waiting -> stringResource(R.string.computers_check_waiting)
    CheckState.Skipped -> stringResource(R.string.computers_check_skipped)
    is CheckState.Passed -> noteOf(state.note) ?: stringResource(R.string.computers_check_passed)
    is CheckState.Warned -> noteOf(state.note) ?: stringResource(R.string.computers_check_passed)
    is CheckState.Failed -> problemOf(state.problem)
}

@Composable
private fun noteOf(note: CheckNote): String? = when (note) {
    CheckNote.None -> null
    is CheckNote.Place -> note.path
    is CheckNote.PlaceFound -> note.path
    is CheckNote.Version -> versionOf(note.verdict)
    is CheckNote.Mode -> modeOf(note)
}

@Composable
private fun versionOf(verdict: VersionVerdict): String = when (verdict) {
    VersionVerdict.Unknown -> stringResource(R.string.computers_check_version_unknown)
    is VersionVerdict.BelowFloor -> verdict.version.toString()
    is VersionVerdict.Tested -> verdict.version.toString()
    is VersionVerdict.Newer -> stringResource(R.string.computers_check_version_newer, verdict.version.toString())
}

@Composable
private fun modeOf(note: CheckNote.Mode): String = when {
    note.rarelyAsks -> stringResource(R.string.computers_check_rarely_asks)
    note.mode == null -> stringResource(R.string.computers_check_mode_default)
    else -> stringResource(R.string.computers_check_mode, note.mode.orEmpty())
}

@Composable
private fun problemOf(problem: CheckProblem): String = when (problem) {
    is CheckProblem.NotReached -> reachOf(problem.reach)

    is CheckProblem.Command -> commandOf(problem.finding)

    is CheckProblem.TooOld -> stringResource(

        R.string.computers_check_too_old,

        problem.version.toString(),

        SHIPPED_RANGE.floor.toString(),
    )

    is CheckProblem.Sessions -> sessionsOf(problem.finding)

    is CheckProblem.Cards -> cardsOf(problem.finding)
}

@Composable
private fun reachOf(reach: Reach): String = stringResource(
    when (reach) {
        Reach.NoNetwork -> R.string.computers_check_no_network
        Reach.Unreachable -> R.string.computers_check_unreachable
        Reach.IdentityNotTrusted -> R.string.computers_check_identity
        Reach.SignInRefused -> R.string.computers_check_key_refused
        Reach.Incompatible -> R.string.computers_check_incompatible
        Reach.Online -> R.string.computers_check_passed
    },
)

@Composable
private fun commandOf(finding: CommandFinding): String = when (finding) {
    is CommandFinding.Found -> finding.path
    CommandFinding.NotFound -> stringResource(R.string.computers_check_not_found)
    is CommandFinding.ChosenNotRunnable -> stringResource(R.string.computers_check_bad_path, finding.path)
    is CommandFinding.DoesNotRun -> stringResource(R.string.computers_check_does_not_run, finding.path)
}

@Composable
private fun sessionsOf(finding: SessionsFinding): String = when (finding) {
    SessionsFinding.Works -> stringResource(R.string.computers_check_passed)
    is SessionsFinding.Off -> offOf(finding.reason)
    is SessionsFinding.Fails -> finding.message.ifEmpty { stringResource(R.string.computers_check_command_failed) }
    SessionsFinding.Unreadable -> stringResource(R.string.computers_check_unreadable)
    SessionsFinding.NoAnswer -> stringResource(R.string.computers_check_no_answer)
}

@Composable
private fun offOf(reason: BackgroundReason): String = when (reason) {
    BackgroundReason.Setting -> stringResource(R.string.computers_check_off_setting)

    BackgroundReason.Environment -> stringResource(R.string.computers_check_off_environment)

    BackgroundReason.TooOld ->

        stringResource(R.string.computers_check_off_too_old, SHIPPED_RANGE.floor.toString())

    BackgroundReason.NotEnabled -> stringResource(R.string.computers_check_off_not_enabled)
}

@Composable
private fun cardsOf(finding: CardsFinding): String = stringResource(
    when (finding) {
        CardsFinding.Watching -> R.string.computers_check_passed
        CardsFinding.Off -> R.string.computers_check_cards_off
        CardsFinding.Declined -> R.string.computers_check_cards_declined
        CardsFinding.NeedsAttention -> R.string.computers_check_cards_attention
        CardsFinding.NotChecked -> R.string.computers_check_cards_unread
    },
)
