package com.vibeskoding.familiar.app.ui.sessions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.sessions.R
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.organise.OverviewCard
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.text.cleanName
import com.vibeskoding.familiar.ui.system.component.ContentSheet
import com.vibeskoding.familiar.ui.system.component.FamiliarIconImage
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val LOCAL_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm xxx")

/** A moment as the person's own clock shows it, with its offset. */
internal fun localTimeOf(millis: Long): String =
    LOCAL_TIME.format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))

private data class Fact(val icon: FamiliarIcon, val name: String, val value: String)

/** The facts of a session, read only (US-019.3); a fact that is not known is left out. */
@Composable
internal fun SessionDetails(card: OverviewCard, nowMillis: Long, onDismiss: () -> Unit) {
    ContentSheet(titleOf(card.entry.row), onDismiss) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(SpacingTokens.padding.toComposeDp()),
            verticalArrangement = Arrangement.spacedBy(SpacingTokens.s3.toComposeDp()),
        ) {
            factsOf(card, nowMillis).forEach { FactRow(it) }
            val older = card.entry.row.olderJobs
            if (older > 0) FamiliarText(pluralStringResource(R.plurals.sessions_older_jobs, older, older))
        }
    }
}

@Composable
private fun factsOf(card: OverviewCard, nowMillis: Long): List<Fact> {
    val row = card.entry.row
    val process = if (row.hasProcess) "${row.pid}" else stringResource(R.string.sessions_not_running)
    return listOfNotNull(
        Fact(FamiliarIcon.Info, stringResource(R.string.sessions_state), stringResource(wordOf(card.activity))),
        Fact(FamiliarIcon.Memory, stringResource(R.string.sessions_process), process),
        cleanName(row.cwd).ifEmpty { null }?.let {
            Fact(FamiliarIcon.Folder, stringResource(R.string.sessions_folder), it)
        },
        Fact(FamiliarIcon.Computer, stringResource(R.string.sessions_computer), card.entry.computerLabel),
        activeText(row, nowMillis)?.let {
            Fact(FamiliarIcon.History, stringResource(R.string.sessions_last_active), it)
        },
        Fact(FamiliarIcon.Key, stringResource(R.string.sessions_session_id), card.entry.ref.sessionId.value),
    )
}

/** The local time with its offset, and how long ago that was. */
@Composable
private fun activeText(row: SessionRow, nowMillis: Long): String? = row.lastActiveAt?.let {
    "${localTimeOf(it)} (${ageText(it, nowMillis)})"
}

@Composable
private fun FactRow(fact: Fact) {
    val muted = FamiliarTheme.palette.surface.foregroundMuted
    Row(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s3.toComposeDp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FamiliarIconImage(fact.icon, label = null, colour = muted)
        Column(Modifier.weight(1f)) {
            FamiliarText(fact.name, role = TextRole.Meta, colour = muted)
            FamiliarText(fact.value)
        }
    }
}
