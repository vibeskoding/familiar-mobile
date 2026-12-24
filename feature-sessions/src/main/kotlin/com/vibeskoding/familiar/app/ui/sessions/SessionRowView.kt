package com.vibeskoding.familiar.app.ui.sessions

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.core.design.Argb
import com.vibeskoding.familiar.core.design.RowTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.design.StateColours
import com.vibeskoding.familiar.core.session.SessionActivity
import com.vibeskoding.familiar.core.session.SessionCard
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.text.AgeUnit
import com.vibeskoding.familiar.core.text.cleanName
import com.vibeskoding.familiar.core.text.compactAge
import com.vibeskoding.familiar.ui.system.R
import com.vibeskoding.familiar.ui.system.component.FamiliarIconImage
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.StatusMark
import com.vibeskoding.familiar.ui.system.component.StatusShape
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/**
 * One session: status, title, age, then the state word and the folder, then what it waits for. All texts come from the
 * computer and are shown as one clean line. The row is not a button: opening a session is not part of the app yet.
 */
@Composable
internal fun SessionRowView(card: SessionCard, nowMillis: Long, modifier: Modifier = Modifier) {
    val row = card.row
    val muted = FamiliarTheme.palette.surface.foregroundMuted
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = RowTokens.sessionTwoLineCompact.toComposeDp())
            .padding(SpacingTokens.s4.toComposeDp(), SpacingTokens.s2.toComposeDp())
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s3.toComposeDp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val shape = if (card.activity == SessionActivity.Working) StatusShape.TurningArc else StatusShape.Disc
        StatusMark(shape, colourOf(card.activity, FamiliarTheme.palette.state))
        Column(Modifier.weight(1f)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s2.toComposeDp()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val title = cleanName(row.name).ifEmpty { stringResource(R.string.untitled_session) }
                FamiliarText(title, Modifier.weight(1f), TextRole.Row, maxLines = 2)
                if (row.kind == SessionRow.KIND_BACKGROUND) {
                    val label = stringResource(R.string.background_session)
                    FamiliarIconImage(FamiliarIcon.Layers, label, colour = muted)
                }
                row.startedAt?.let { FamiliarText(ageText(it, nowMillis), role = TextRole.Meta, colour = muted) }
            }
            StateLine(card, muted)
            cleanName(row.waitingFor).takeIf { it.isNotEmpty() }?.let {
                FamiliarText(stringResource(R.string.waiting_for, it), role = TextRole.Meta, maxLines = 2)
            }
        }
    }
}

@Composable
private fun StateLine(card: SessionCard, muted: Argb) {
    val palette = FamiliarTheme.palette
    val colour = if (card.activity == SessionActivity.NeedsYou) palette.state.waitingText else muted
    Row(horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s2.toComposeDp())) {
        FamiliarText(stringResource(wordOf(card.activity)), role = TextRole.Meta, colour = colour)
        folderOf(card.row.cwd)?.let { FamiliarText(it, role = TextRole.Meta, colour = muted, maxLines = 1) }
    }
}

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

private fun colourOf(activity: SessionActivity, colours: StateColours): Argb = when (activity) {
    SessionActivity.NeedsYou -> colours.waiting
    SessionActivity.Working -> colours.working
    SessionActivity.OpenOnComputer -> colours.panel
    SessionActivity.Done -> colours.done
    SessionActivity.Stopped -> colours.stopped
    SessionActivity.Saved -> colours.saved
    SessionActivity.Interrupted -> colours.interrupted
    SessionActivity.Rewound -> colours.rewound
}
