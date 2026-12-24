package com.vibeskoding.familiar.app.ui.report

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.settings.R
import com.vibeskoding.familiar.core.format.LocalTimes
import com.vibeskoding.familiar.core.report.Problem
import com.vibeskoding.familiar.core.report.redact.HiddenKind
import com.vibeskoding.familiar.core.report.redact.partsOf
import com.vibeskoding.familiar.ui.system.component.AreaChip
import java.util.TimeZone

private const val MILLIS_PER_MINUTE = 60_000

private val phoneTimes = LocalTimes { atMillis -> TimeZone.getDefault().getOffset(atMillis) / MILLIS_PER_MINUTE }

/** When a problem last happened and how often. */
@Composable
internal fun whenAndHowOften(problem: Problem): String {
    val day = phoneTimes.date(problem.lastAtMillis)
    val time = phoneTimes.time(problem.lastAtMillis)
    return pluralStringResource(R.plurals.settings_report_times, problem.count, day, time, problem.count)
}

/** "7 items hidden: 3 paths, 2 hosts", or that nothing needed to be. */
@Composable
internal fun hiddenSummary(hidden: Map<HiddenKind, Int>): String {
    val total = hidden.values.sum()
    if (total == 0) return stringResource(R.string.settings_report_hidden_none)
    val kinds = hidden.entries.sortedByDescending { it.value }
        .map { (kind, count) -> pluralStringResource(namesOf(kind), count, count) }
    return pluralStringResource(R.plurals.settings_report_hidden, total, total, kinds.joinToString(", "))
}

private fun namesOf(kind: HiddenKind): Int = when (kind) {
    HiddenKind.Secret -> R.plurals.settings_report_secrets
    HiddenKind.Key -> R.plurals.settings_report_keys
    HiddenKind.Fingerprint -> R.plurals.settings_report_fingerprints
    HiddenKind.KeyFile -> R.plurals.settings_report_key_files
    HiddenKind.PushToken -> R.plurals.settings_report_push_tokens
    HiddenKind.PairingSecret -> R.plurals.settings_report_pairing
    HiddenKind.Host -> R.plurals.settings_report_hosts
    HiddenKind.Address -> R.plurals.settings_report_addresses
    HiddenKind.Name -> R.plurals.settings_report_names
    HiddenKind.Path -> R.plurals.settings_report_paths
    HiddenKind.Email -> R.plurals.settings_report_emails
    HiddenKind.Number -> R.plurals.settings_report_numbers
    HiddenKind.Remote -> R.plurals.settings_report_remotes
    HiddenKind.ChatLine -> R.plurals.settings_report_chat
    HiddenKind.HiddenText -> R.plurals.settings_report_chosen
}

/** The marks of the redactor in [text] as chips; a screen reader hears each as "hidden host". O(length). */
@Composable
internal fun chipsOf(text: String): List<AreaChip> {
    var start = 0
    return partsOf(text).mapNotNull { part ->
        val from = start
        start += part.text.length
        if (!part.isMark) return@mapNotNull null
        AreaChip(from, start, stringResource(R.string.settings_report_hidden_value, part.text.trim('[', ']')))
    }
}
