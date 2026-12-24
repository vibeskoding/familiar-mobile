package com.vibeskoding.familiar.app.presentation.approvals

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.host.approval.HookPackages
import com.vibeskoding.familiar.host.approval.InstallError

/** The part of the setup page that takes everything of ours off a computer again (US-014). */
class CardsRemoval internal constructor(private val packages: HookPackages, private val steps: SetupSteps) {
    /** Asks before a removal, with the copy that could be put back instead. */
    fun ask(computerId: Long) = steps.begin(computerId, SetupStep.Reading) {
        when (val backup = packages.backup(computerId)) {
            is Outcome.Failure -> steps.overview(backup.error)

            is Outcome.Success ->
                SetupWork(SetupStep.AskingRemoval(backup.value?.let(::backupOf)), backup = backup.value)
        }
    }

    /** Removes our entries and files and keeps every other change of the settings file. */
    fun remove(computerId: Long) = steps.begin(computerId, SetupStep.Removing) {
        steps.overview(packages.uninstall(computerId).errorOrNull())
    }

    /** Removes our files and lets the computer put the copy back that the person saw. */
    fun restore(computerId: Long) = steps.begin(computerId, SetupStep.Removing) { before ->
        val backup = before?.backup
        // Without the copy that the person saw this would be the other removal, which they did not choose.
        val refused = InstallError.SettingsChanged.takeIf { backup == null }
        steps.overview(refused ?: packages.uninstall(computerId, backup).errorOrNull())
    }
}
