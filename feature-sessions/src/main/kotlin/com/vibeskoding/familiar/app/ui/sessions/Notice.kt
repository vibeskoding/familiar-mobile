package com.vibeskoding.familiar.app.ui.sessions

import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.presentation.sessions.ConnectionUi
import com.vibeskoding.familiar.app.presentation.sessions.ListProblem
import com.vibeskoding.familiar.app.presentation.sessions.RetryReason
import com.vibeskoding.familiar.app.presentation.sessions.SessionsUi
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.R
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarIconImage
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp
import java.util.Date

/** What is wrong, how old the list is, and Retry; nothing while all is well. */
@Composable
internal fun Notice(ui: SessionsUi, commandName: String, onRefresh: () -> Unit) {
    val text = ui.problem?.let { problemText(it, commandName) }
        ?: (ui.connection as? ConnectionUi.Retrying)?.let { stringResource(reasonText(it.reason)) }
        ?: return
    val palette = FamiliarTheme.palette
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.surface.surfaceVariant.toColor())
            .padding(SpacingTokens.s4.toComposeDp(), SpacingTokens.s2.toComposeDp()),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s2.toComposeDp())) {
            FamiliarIconImage(FamiliarIcon.Warning, label = null, colour = palette.accent.warning)
            FamiliarText(text, Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite })
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FamiliarText(ui.readAtMillis?.let { updatedText(it) }.orEmpty(), role = TextRole.Meta)
            FamiliarButton(stringResource(R.string.retry_now), onRefresh)
        }
    }
}

/** The clock time in the user's own 12 or 24 hour format and time zone. */
@Composable
internal fun updatedText(readAtMillis: Long): String =
    stringResource(R.string.updated_at, DateFormat.getTimeFormat(LocalContext.current).format(Date(readAtMillis)))

@StringRes
private fun reasonText(reason: RetryReason): Int = when (reason) {
    RetryReason.UnknownName -> R.string.reason_unknown_name
    RetryReason.Refused -> R.string.reason_refused
    RetryReason.TimedOut -> R.string.reason_timed_out
    RetryReason.NoRoute -> R.string.reason_no_route
    RetryReason.NotSsh -> R.string.reason_not_ssh
    RetryReason.Interrupted -> R.string.reason_interrupted
}

@Composable
internal fun problemText(problem: ListProblem, commandName: String): String = when (problem) {
    ListProblem.NoCommand -> stringResource(R.string.problem_no_command, commandName)

    is ListProblem.CommandFailed ->
        stringResource(R.string.problem_command_failed, commandName, problem.exitCode, problem.message)

    ListProblem.NotAList -> stringResource(R.string.problem_not_a_list, commandName)

    ListProblem.TooSlow -> stringResource(R.string.problem_too_slow)
}
