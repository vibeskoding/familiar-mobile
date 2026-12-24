package com.vibeskoding.familiar.app.ui.sessions

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.presentation.sessions.BackgroundNotice
import com.vibeskoding.familiar.app.presentation.sessions.ListEvent
import com.vibeskoding.familiar.app.sessions.R
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.session.BackgroundOff
import com.vibeskoding.familiar.core.text.cleanName
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/**
 * Why a computer has no background sessions, what is missing and what still works (US-228.1). It is one line once the
 * person is fine with it. No button changes the setting: only the person can, on the computer (DEC-223).
 */
@Composable
internal fun BackgroundCard(notice: BackgroundNotice, onEvent: (ListEvent) -> Unit, modifier: Modifier = Modifier) {
    val muted = FamiliarTheme.palette.surface.foregroundMuted
    val gap = SpacingTokens.s2.toComposeDp()
    val label = cleanName(notice.label)
    val ground = modifier.fillMaxWidth().background(FamiliarTheme.palette.surface.surfaceVariant.toColor())
        .padding(SpacingTokens.padding.toComposeDp(), SpacingTokens.s2.toComposeDp())
    if (notice.isAccepted) {
        Row(ground, Arrangement.spacedBy(gap), Alignment.CenterVertically) {
            val text = stringResource(R.string.sessions_background_off_line, label)
            FamiliarText(text, Modifier.weight(1f), TextRole.Meta, muted, maxLines = 1)
            FamiliarButton(
                label = stringResource(R.string.sessions_background_why),
                onClick = { onEvent(ListEvent.ExplainBackground(notice.computerId)) },
            )
        }
    } else {
        Column(ground, Arrangement.spacedBy(gap)) {
            FamiliarText(stringResource(R.string.sessions_background_off_title, label), role = TextRole.Row)
            FamiliarText(backgroundText(notice.reason))
            FamiliarText(stringResource(R.string.sessions_background_missing), role = TextRole.Meta, colour = muted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(gap)) {
                FamiliarButton(
                    label = stringResource(R.string.sessions_background_keep),
                    onClick = { onEvent(ListEvent.KeepBackgroundOff(notice.computerId)) },
                )
            }
        }
    }
}

/** The reason in one line, and who can change it. */
@Composable
internal fun backgroundText(reason: BackgroundOff): String = when (reason) {
    BackgroundOff.Setting -> stringResource(R.string.sessions_background_by_setting)
    BackgroundOff.Environment -> stringResource(R.string.sessions_background_by_environment)
    BackgroundOff.TooOld -> stringResource(R.string.sessions_background_too_old)
    BackgroundOff.NotEnabled -> stringResource(R.string.sessions_background_not_enabled)
}
