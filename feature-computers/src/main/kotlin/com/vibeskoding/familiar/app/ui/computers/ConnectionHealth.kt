package com.vibeskoding.familiar.app.ui.computers

import android.content.Context
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.computers.R
import com.vibeskoding.familiar.core.connection.BackgroundStop
import com.vibeskoding.familiar.core.connection.StopReason
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole

/** Says that notifications may be missing (US-057.5). It stays until the person puts it away. */
@Composable
internal fun BackgroundStopNotice(stop: BackgroundStop, putAway: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        FamiliarText(sentenceOf(stop))
        FamiliarButton(stringResource(R.string.computers_health_put_away), putAway)
    }
}

/** The log of all stops, the newest first (US-057.5). */
@Composable
internal fun ConnectionHealth(stops: List<BackgroundStop>) {
    val muted = FamiliarTheme.palette.surface.foregroundMuted
    FamiliarText(stringResource(R.string.computers_health), Modifier.semantics { heading() }, TextRole.Row)
    if (stops.isEmpty()) FamiliarText(stringResource(R.string.computers_health_none), colour = muted)
    stops.forEach { stop ->
        Column {
            FamiliarText(stringResource(wordOf(stop.reason)))
            FamiliarText(periodOf(stop), role = TextRole.Meta, colour = muted)
        }
    }
}

/** A failure of the app is not the work of Android, so it is not called so. */
@Composable
private fun sentenceOf(stop: BackgroundStop): String {
    val ended = stop.endedAtMillis ?: return stringResource(R.string.computers_health_stopped)
    val sentence = when (stop.reason) {
        StopReason.Fault -> R.string.computers_health_failed_at

        StopReason.System, StopReason.Closed, StopReason.Updated, StopReason.Restarted, StopReason.Unknown,
        -> R.string.computers_health_stopped_at
    }
    return stringResource(sentence, momentOf(ended, LocalContext.current))
}

/** From the start of the connection to its end, and when the app ran again: nothing was reported in between. */
@Composable
private fun periodOf(stop: BackgroundStop): String {
    val context = LocalContext.current
    val started = stringResource(R.string.computers_health_started, momentOf(stop.startedAtMillis, context))
    val ended = stop.endedAtMillis?.let { stringResource(R.string.computers_health_ended, momentOf(it, context)) }
    val noticed = stringResource(R.string.computers_health_noticed, momentOf(stop.noticedAtMillis, context))
    return listOfNotNull(started, ended, noticed).joinToString(" · ")
}

/** The time in the format and time zone of the phone, with the date when it was not today. */
private fun momentOf(epochMillis: Long, context: Context): String {
    val day = if (DateUtils.isToday(epochMillis)) 0 else DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH
    return DateUtils.formatDateTime(context, epochMillis, DateUtils.FORMAT_SHOW_TIME or day)
}

private fun wordOf(reason: StopReason): Int = when (reason) {
    StopReason.System -> R.string.computers_health_by_system
    StopReason.Closed -> R.string.computers_health_closed
    StopReason.Fault -> R.string.computers_health_fault
    StopReason.Updated -> R.string.computers_health_updated
    StopReason.Restarted -> R.string.computers_health_restarted
    StopReason.Unknown -> R.string.computers_health_unknown
}
