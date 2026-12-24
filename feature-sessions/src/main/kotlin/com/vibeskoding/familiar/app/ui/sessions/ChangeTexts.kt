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
    ChangeProblem.FolderGone -> resources.getString(R.string.sessions_change_folder_gone)
    ChangeProblem.NotStopped -> resources.getString(R.string.sessions_change_not_stopped)
    ChangeProblem.NotSeen -> resources.getString(R.string.sessions_change_not_seen)
    ChangeProblem.NoConnection -> resources.getString(R.string.sessions_change_no_connection)
    is ChangeProblem.Refused -> resources.getString(R.string.sessions_change_refused, problem.message)
}
