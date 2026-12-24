package com.vibeskoding.familiar.app.ui.sessions

import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.presentation.sessions.ListProblem
import com.vibeskoding.familiar.core.session.SessionActivity
import com.vibeskoding.familiar.core.text.AgeUnit
import com.vibeskoding.familiar.core.text.cleanName
import com.vibeskoding.familiar.core.text.compactAge
import com.vibeskoding.familiar.ui.system.R
import java.util.Date

/** The last part of the folder path; the root folder is itself. */
internal fun folderOf(cwd: String?): String? {
    val path = cleanName(cwd)
    return path.trimEnd('/').substringAfterLast('/').ifEmpty { path }.takeIf { it.isNotEmpty() }
}

@Composable
internal fun ageText(startedAt: Long, nowMillis: Long): String {
    val age = compactAge(startedAt, nowMillis)
    return when (age.unit) {
        AgeUnit.Now -> stringResource(R.string.age_now)
        AgeUnit.Minutes -> stringResource(R.string.age_minutes, age.amount)
        AgeUnit.Hours -> stringResource(R.string.age_hours, age.amount)
        AgeUnit.Days -> stringResource(R.string.age_days, age.amount)
    }
}

@StringRes
internal fun wordOf(activity: SessionActivity): Int = when (activity) {
    SessionActivity.NeedsYou -> R.string.word_needs_you
    SessionActivity.Working -> R.string.word_working
    SessionActivity.OpenOnComputer -> R.string.word_open
    SessionActivity.Done -> R.string.word_done
    SessionActivity.Stopped -> R.string.word_stopped
    SessionActivity.Saved -> R.string.word_saved
    SessionActivity.Interrupted -> R.string.word_interrupted
    SessionActivity.Rewound -> R.string.word_rewound
}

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
