package com.vibeskoding.familiar.app.ui.sessions

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.presentation.sessions.ListEvent
import com.vibeskoding.familiar.app.presentation.sessions.RemovalsUi
import com.vibeskoding.familiar.app.sessions.R
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** The sessions that leave the background list soon, and the way to take them back (SC-55). */
@Composable
internal fun RemovalBar(removals: RemovalsUi, onEvent: (ListEvent) -> Unit, modifier: Modifier = Modifier) {
    val single = removals.sessions.singleOrNull()
    val count = removals.sessions.size
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(FamiliarTheme.palette.surface.surfaceVariant.toColor())
            .padding(SpacingTokens.padding.toComposeDp()),
        horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s3.toComposeDp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val text = if (single != null) {
            stringResource(R.string.sessions_removal_one, titleOf(single.row), removals.secondsLeft)
        } else {
            pluralStringResource(R.plurals.sessions_removal_many, count, count)
        }
        val restore = if (single != null) R.string.sessions_removal_restore else R.string.sessions_removal_restore_all
        FamiliarText(text, Modifier.weight(1f))
        FamiliarButton(
            label = stringResource(restore),
            onClick = { onEvent(ListEvent.TakeBack(removals.sessions.map { it.ref })) },
        )
    }
}
