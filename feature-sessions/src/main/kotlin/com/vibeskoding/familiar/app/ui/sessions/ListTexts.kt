package com.vibeskoding.familiar.app.ui.sessions

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.presentation.sessions.ListProblem
import com.vibeskoding.familiar.ui.system.R
import java.util.Date

/** The clock time in the user's own 12 or 24 hour format and time zone. */
@Composable
internal fun updatedText(readAtMillis: Long): String =
    stringResource(R.string.updated_at, DateFormat.getTimeFormat(LocalContext.current).format(Date(readAtMillis)))

@Composable
internal fun problemText(problem: ListProblem, commandName: String): String = when (problem) {
    ListProblem.NoCommand -> stringResource(R.string.problem_no_command, commandName)

    is ListProblem.CommandFailed ->
        stringResource(R.string.problem_command_failed, commandName, problem.exitCode, problem.message)

    ListProblem.NotAList -> stringResource(R.string.problem_not_a_list, commandName)

    ListProblem.TooSlow -> stringResource(R.string.problem_too_slow)
}
