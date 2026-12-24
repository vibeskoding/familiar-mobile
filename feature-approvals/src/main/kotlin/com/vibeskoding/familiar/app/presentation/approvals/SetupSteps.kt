package com.vibeskoding.familiar.app.presentation.approvals

import com.vibeskoding.familiar.core.report.ProblemRecorder
import com.vibeskoding.familiar.host.approval.InstallError
import com.vibeskoding.familiar.host.approval.InstallPlan
import com.vibeskoding.familiar.host.approval.SettingsBackup
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A step with what it was made from: the screen gets the words, and the port gets its own object back. */
internal class SetupWork(val step: SetupStep, val plan: InstallPlan? = null, val backup: SettingsBackup? = null)

/**
 * What the setup page of each computer is doing (pattern: state machine). At most one piece of work runs for a
 * computer, and it runs in [scope], which outlives the page.
 */
internal class SetupSteps(private val record: ProblemRecorder, private val scope: CoroutineScope) {
    private val works = MutableStateFlow<Map<Long, SetupWork>>(emptyMap())

    fun of(computerId: Long): Flow<SetupStep> =
        works.map { it[computerId]?.step ?: SetupStep.Overview() }.distinctUntilChanged()

    fun now(computerId: Long): SetupStep = works.value[computerId]?.step ?: SetupStep.Overview()

    /** Closes an open question without an answer. */
    fun close(computerId: Long) = works.update { all ->
        if (all[computerId].isBusy()) all else all - computerId
    }

    /** Back to the state of the computer, with why the last step did not work; that is recorded, too. */
    fun overview(error: InstallError?): SetupWork {
        if (error != null) record.cardFailed(reasonOf(error))
        return SetupWork(SetupStep.Overview(error?.let(::problemOf)))
    }

    /**
     * Shows [step] and runs [action] with what was there before, unless something runs for this computer already. One
     * atomic step decides which press wins.
     */
    fun begin(computerId: Long, step: SetupStep, action: suspend (SetupWork?) -> SetupWork) {
        val before = works.getAndUpdate { all ->
            if (all[computerId].isBusy()) all else all + (computerId to SetupWork(step))
        }[computerId]
        if (before.isBusy()) return
        scope.launch {
            val after = action(before)
            works.update { it + (computerId to after) }
        }
    }

    private fun SetupWork?.isBusy() = this?.step?.isBusy == true
}
