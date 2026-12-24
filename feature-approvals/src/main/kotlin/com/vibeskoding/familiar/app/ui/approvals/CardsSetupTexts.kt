package com.vibeskoding.familiar.app.ui.approvals

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.approvals.R
import com.vibeskoding.familiar.app.presentation.approvals.CardsUi
import com.vibeskoding.familiar.app.presentation.approvals.FileUse
import com.vibeskoding.familiar.app.presentation.approvals.SetupProblem
import com.vibeskoding.familiar.core.approval.cardLine

/** True when files of this phone are on the computer, so that they can be removed. */
internal fun isInstalled(cards: CardsUi): Boolean = when (cards) {
    CardsUi.On, CardsUi.Outdated, CardsUi.Changed, CardsUi.AppTooOld, is CardsUi.NewPhones -> true
    CardsUi.NotChecked, is CardsUi.Off -> false
    is CardsUi.CliTooOld -> cards.installed
}

internal fun stateOf(cards: CardsUi): Int = when (cards) {
    CardsUi.NotChecked -> R.string.approvals_setup_not_checked

    is CardsUi.Off ->
        if (cards.declined) R.string.approvals_setup_declined else R.string.approvals_setup_not_installed

    CardsUi.On -> R.string.approvals_setup_on

    CardsUi.Outdated -> R.string.approvals_setup_outdated

    CardsUi.AppTooOld -> R.string.approvals_setup_app_too_old

    is CardsUi.CliTooOld -> R.string.approvals_setup_cli_old

    CardsUi.Changed -> R.string.approvals_setup_changed

    is CardsUi.NewPhones -> R.string.approvals_setup_new_phone
}

internal fun explanationOf(cards: CardsUi): Int = when (cards) {
    CardsUi.NotChecked -> R.string.approvals_setup_not_checked_body
    is CardsUi.Off -> R.string.approvals_setup_not_installed_body
    CardsUi.On -> R.string.approvals_setup_on_body
    CardsUi.Outdated -> R.string.approvals_setup_outdated_body
    CardsUi.AppTooOld -> R.string.approvals_setup_app_too_old_body
    is CardsUi.CliTooOld -> R.string.approvals_setup_cli_old_body
    CardsUi.Changed -> R.string.approvals_setup_changed_body
    is CardsUi.NewPhones -> R.string.approvals_setup_new_phone_body
}

internal fun wordOf(use: FileUse): Int = when (use) {
    FileUse.Hook -> R.string.approvals_file_hook
    FileUse.CurrentVersion -> R.string.approvals_file_current
    FileUse.Phones -> R.string.approvals_file_phones
    FileUse.ComputerId -> R.string.approvals_file_computer
    FileUse.Requests -> R.string.approvals_file_requests
    FileUse.Events -> R.string.approvals_file_events
}

/** The one line of a notice. [detailOf] says the rest on the page. */
internal fun noticeOf(problem: SetupProblem): Int = when (problem) {
    SetupProblem.HooksDisabled -> R.string.approvals_setup_short_disabled
    SetupProblem.NotConfirmed -> R.string.approvals_error_cancelled
    SetupProblem.Key -> R.string.approvals_setup_short_key
    SetupProblem.NotReached -> R.string.approvals_setup_short_host
    SetupProblem.SettingsChanged -> R.string.approvals_setup_short_settings_changed
    SetupProblem.SettingsUnreadable -> R.string.approvals_setup_short_settings
    is SetupProblem.ToolMissing -> R.string.approvals_setup_short_tool
    is SetupProblem.TwoFolders -> R.string.approvals_setup_short_two_folders
    is SetupProblem.UnsafeFolder -> R.string.approvals_setup_short_folder
}

/** What went wrong and the next step. Paths come from the computer, so their characters are made visible. */
@Composable
internal fun detailOf(problem: SetupProblem): String = when (problem) {
    SetupProblem.HooksDisabled -> stringResource(R.string.approvals_setup_error_disabled)

    SetupProblem.NotConfirmed -> stringResource(R.string.approvals_error_cancelled)

    SetupProblem.Key -> stringResource(R.string.approvals_setup_error_key)

    SetupProblem.NotReached -> stringResource(R.string.approvals_setup_error_host)

    SetupProblem.SettingsChanged -> stringResource(R.string.approvals_setup_error_settings_changed)

    SetupProblem.SettingsUnreadable -> stringResource(R.string.approvals_setup_error_settings)

    is SetupProblem.ToolMissing -> stringResource(R.string.approvals_setup_error_tool, cardLine(problem.tool))

    is SetupProblem.UnsafeFolder -> stringResource(R.string.approvals_setup_error_folder, cardLine(problem.path))

    is SetupProblem.TwoFolders -> stringResource(
        R.string.approvals_setup_error_two_folders,
        cardLine(problem.connection),
        cardLine(problem.terminal),
    )
}
