package com.vibeskoding.familiar.app.ui.projects

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.presentation.projects.FolderProblem
import com.vibeskoding.familiar.app.presentation.projects.StartProblem
import com.vibeskoding.familiar.app.sessions.R
import com.vibeskoding.familiar.app.ui.sessions.backgroundText
import com.vibeskoding.familiar.core.project.KnownProject
import com.vibeskoding.familiar.core.project.nameOfPath
import com.vibeskoding.familiar.core.text.cleanName

/** The last part of the folder on one clean line; invisible characters never reach the screen. */
internal fun nameOf(folder: String): String = cleanName(nameOfPath(folder)).ifEmpty { cleanName(folder) }

/** "desk · /w/app · 3 sessions". */
@Composable
internal fun placeOf(project: KnownProject, computer: String?): String = listOfNotNull(
    computer,
    cleanName(project.ref.folder),
    project.sessions?.count?.let { pluralStringResource(R.plurals.sessions_projects_sessions, it, it) },
).joinToString(" · ")

@Composable
internal fun problemText(problem: FolderProblem): String = stringResource(
    when (problem) {
        FolderProblem.NotFound -> R.string.sessions_folders_not_found
        FolderProblem.NotAFolder -> R.string.sessions_folders_is_a_file
        FolderProblem.NotAllowed -> R.string.sessions_folders_not_allowed
        FolderProblem.NoConnection -> R.string.sessions_folders_no_connection
    },
)

/** Why no session opened, and what the person can do. */
@Composable
internal fun startProblemText(problem: StartProblem, commandName: String): String = when (problem) {
    StartProblem.NoPrompt -> stringResource(R.string.sessions_new_session_no_prompt)
    StartProblem.FolderGone -> stringResource(R.string.sessions_projects_folder_gone)
    StartProblem.NotListed -> stringResource(R.string.sessions_new_session_not_listed)
    StartProblem.ConnectionFailed -> stringResource(R.string.sessions_new_session_connection_failed)
    is StartProblem.NotTrusted -> notTrustedText(nameOf(problem.project.folder), commandName)
    is StartProblem.NoBackground -> stringResource(R.string.sessions_background_needed, backgroundText(problem.reason))
    is StartProblem.Refused -> stringResource(R.string.sessions_new_session_refused, problem.message, commandName)
}

@Composable
private fun notTrustedText(folder: String, commandName: String): String =
    stringResource(R.string.sessions_new_session_not_trusted, folder, commandName)
