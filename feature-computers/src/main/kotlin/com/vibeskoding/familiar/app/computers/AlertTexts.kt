package com.vibeskoding.familiar.app.computers

import android.content.res.Resources
import com.vibeskoding.familiar.core.approval.cardLine
import com.vibeskoding.familiar.core.notify.AlertKind
import com.vibeskoding.familiar.core.notify.AwaySummary
import com.vibeskoding.familiar.core.notify.SessionAlert

private const val SEPARATOR = " · "
private const val MAX_LINES = 2
private const val ELLIPSIS = "…"

/** Technical safeguard: a notification travels through a 1 MB buffer of Android, and two lines show no more. */
private const val MAX_LINE = 160

/** The words of one alert. Everything the computer wrote has its hidden characters made visible. */
internal data class AlertText(val title: String, val text: String, val onLockScreen: String)

internal fun textOf(resources: Resources, alert: SessionAlert): AlertText {
    val detail = twoLines(alert.detail.orEmpty())
    val text = when (alert.kind) {
        AlertKind.Approval -> resources.getString(R.string.computers_alert_approval, detail)
        AlertKind.Question -> resources.getString(R.string.computers_alert_question)
        AlertKind.PlanReview -> resources.getString(R.string.computers_alert_plan)
        AlertKind.Waiting -> resources.getString(R.string.computers_alert_waiting)
        AlertKind.Finished -> resources.getString(R.string.computers_alert_finished)
        AlertKind.Stopped -> resources.getString(R.string.computers_alert_stopped)
    }
    val onLockScreen = when {
        alert.kind.needsPerson -> R.string.computers_alert_hidden_waiting
        alert.kind == AlertKind.Finished -> R.string.computers_alert_hidden_finished
        else -> R.string.computers_alert_hidden_stopped
    }
    val title = listOf(cardLine(alert.computer), twoLines(alert.name.orEmpty()).lineSequence().first())
    return AlertText(title.filter { it.isNotEmpty() }.joinToString(SEPARATOR), text, resources.getString(onLockScreen))
}

/** "While you were away: 2 done, 1 needs you" (US-058.1): only what happened, and no zero. */
internal fun awayText(resources: Resources, summary: AwaySummary): String {
    fun counted(id: Int, count: Int): String? = if (count > 0) resources.getQuantityString(id, count, count) else null

    val events = listOfNotNull(
        counted(R.plurals.computers_away_finished, summary.finished),
        counted(R.plurals.computers_away_stopped, summary.stopped),
        counted(R.plurals.computers_notice_waiting, summary.waiting),
    )
    return resources.getString(R.string.computers_away, events.joinToString(", "))
}

/** At most two lines of [raw], made safe to read. It never reads more of [raw] than that. O(1). */
internal fun twoLines(raw: String): String {
    val lines = raw.trim().lineSequence().take(MAX_LINES + 1).map(::cut).toList()
    val shown = lines.take(MAX_LINES).joinToString("\n")
    return if (lines.size > MAX_LINES) shown + ELLIPSIS else shown
}

private fun cut(line: String): String {
    if (line.length <= MAX_LINE) return cardLine(line)
    val end = if (line[MAX_LINE - 1].isHighSurrogate()) MAX_LINE - 1 else MAX_LINE
    return cardLine(line.substring(0, end)) + ELLIPSIS
}
