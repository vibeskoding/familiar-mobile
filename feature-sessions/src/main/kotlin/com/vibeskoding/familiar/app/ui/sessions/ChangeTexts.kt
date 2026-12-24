package com.vibeskoding.familiar.app.ui.sessions

import android.content.res.Resources
import com.vibeskoding.familiar.app.presentation.sessions.ChangeProblem
import com.vibeskoding.familiar.app.sessions.R

/** Why a session was not changed, and what the person can do. */
internal fun problemText(problem: ChangeProblem, resources: Resources): String = when (problem) {
    ChangeProblem.NoName -> resources.getString(R.string.sessions_organise_enter_name)

    ChangeProblem.HeldElsewhere -> resources.getString(R.string.sessions_change_held)

    ChangeProblem.Busy -> resources.getString(R.string.sessions_change_busy)

    ChangeProblem.InProgress -> resources.getString(R.string.sessions_change_in_progress)

    ChangeProblem.NotRunning -> resources.getString(R.string.sessions_change_not_running)

    ChangeProblem.OwnWorktree -> resources.getString(R.string.sessions_change_own_worktree)

    is ChangeProblem.ScratchFiles ->
        resources.getQuantityString(R.plurals.sessions_change_scratch, problem.count, problem.count)

    ChangeProblem.FolderGone -> resources.getString(R.string.sessions_change_folder_gone)

    ChangeProblem.NotStopped -> resources.getString(R.string.sessions_change_not_stopped)

    ChangeProblem.NotSeen -> resources.getString(R.string.sessions_change_not_seen)

    ChangeProblem.NoConnection -> resources.getString(R.string.sessions_change_no_connection)

    ChangeProblem.NothingToDelete -> resources.getString(R.string.sessions_trash_nothing)

    ChangeProblem.PlanGrew -> resources.getString(R.string.sessions_trash_grew)

    ChangeProblem.Outside -> resources.getString(R.string.sessions_trash_outside)

    ChangeProblem.InTheWay -> resources.getString(R.string.sessions_trash_in_the_way)

    ChangeProblem.TrashDamaged -> resources.getString(R.string.sessions_trash_damaged)

    is ChangeProblem.NotMoved -> {
        val id = if (problem.putBack) R.string.sessions_trash_not_moved else R.string.sessions_trash_half_moved
        resources.getString(id, problem.path, problem.folder)
    }

    is ChangeProblem.Refused -> resources.getString(R.string.sessions_change_refused, problem.message)
}
