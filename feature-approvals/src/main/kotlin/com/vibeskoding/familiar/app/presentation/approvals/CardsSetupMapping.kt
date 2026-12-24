package com.vibeskoding.familiar.app.presentation.approvals

import com.vibeskoding.familiar.host.approval.CardsState
import com.vibeskoding.familiar.host.approval.InstallError
import com.vibeskoding.familiar.host.approval.InstallPlan
import com.vibeskoding.familiar.host.approval.PairedPhone
import com.vibeskoding.familiar.host.approval.PlannedUse
import com.vibeskoding.familiar.host.approval.SettingsBackup
import com.vibeskoding.familiar.host.security.KeyError
import com.vibeskoding.familiar.host.security.PersonCheckError
import kotlin.time.Duration.Companion.seconds

internal fun cardsOf(state: CardsState): CardsUi = when (state) {
    CardsState.AppTooOld -> CardsUi.AppTooOld
    CardsState.Changed -> CardsUi.Changed
    is CardsState.CliTooOld -> CardsUi.CliTooOld(state.installed)
    is CardsState.NewPhones -> CardsUi.NewPhones(state.phones.map(::phoneOf))
    CardsState.NotChecked -> CardsUi.NotChecked
    is CardsState.Off -> CardsUi.Off(state.declined)
    CardsState.Outdated -> CardsUi.Outdated
    CardsState.Watching -> CardsUi.On
}

/** Every phone that Familiar wrote has a name; a line in another form has none and can only be removed. */
private fun phoneOf(phone: PairedPhone) = PhoneUi(phone.name, phone.fingerprint, known = phone.name.isNotEmpty())

/** The lines that go come first, then every line of ours that is in the file afterwards. O(n) for n lines. */
internal fun consentOf(plan: InstallPlan): ConsentUi {
    val before = plan.replaced.toSet()
    val after = plan.entries.toSet()
    val gone = plan.replaced.filterNot { it in after }.map { SettingsLine(it, LineChange.Removed) }
    val present = plan.entries.map { SettingsLine(it, if (it in before) LineChange.Same else LineChange.Added) }
    return ConsentUi(
        settingsPath = plan.settingsPath,
        lines = gone + present,
        files = plan.files.map { FileUi(it.path, useOf(it.use)) },
        backupFolder = plan.backupFolder,
        otherPhones = plan.otherPhones.map(::phoneOf),
        waitMinutes = plan.waitSeconds.seconds.inWholeMinutes.toInt(),
    )
}

private fun useOf(use: PlannedUse): FileUse = when (use) {
    PlannedUse.Hook -> FileUse.Hook
    PlannedUse.CurrentVersion -> FileUse.CurrentVersion
    PlannedUse.Phones -> FileUse.Phones
    PlannedUse.ComputerId -> FileUse.ComputerId
    PlannedUse.Requests -> FileUse.Requests
    PlannedUse.Events -> FileUse.Events
}

private fun keyProblemOf(error: KeyError): SetupProblem =
    if (error == KeyError.NotConfirmed(PersonCheckError.Cancelled)) SetupProblem.NotConfirmed else SetupProblem.Key

internal fun backupOf(backup: SettingsBackup): BackupUi =
    BackupUi(backup.name, backup.savedAtMillis, backup.settingsPath, backup.settingsChangedAtMillis)

internal fun problemOf(error: InstallError): SetupProblem = when (error) {
    InstallError.HooksDisabled -> SetupProblem.HooksDisabled
    is InstallError.Host -> SetupProblem.NotReached
    is InstallError.Key -> keyProblemOf(error.cause)
    InstallError.SettingsChanged -> SetupProblem.SettingsChanged
    InstallError.SettingsUnreadable -> SetupProblem.SettingsUnreadable
    is InstallError.ToolMissing -> SetupProblem.ToolMissing(error.tool)
    is InstallError.TwoConfigFolders -> SetupProblem.TwoFolders(error.connection, error.terminal)
    is InstallError.UnsafeFolder -> SetupProblem.UnsafeFolder(error.path)
}
