package com.vibeskoding.familiar.app.ui.composer

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.composer.R
import com.vibeskoding.familiar.app.presentation.composer.SessionHold
import com.vibeskoding.familiar.core.compose.SessionHolder
import com.vibeskoding.familiar.core.design.ControlTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.component.ContentSheet
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** Stands in for the message box while something else holds the session (US-027.13, US-049.1, US-050.1). */
@Composable
internal fun ReadOnlyLine(hold: SessionHold, modifier: Modifier = Modifier) {
    var helps by rememberSaveable { mutableStateOf(false) }
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = ControlTokens.composerFooter.toComposeDp())
            .padding(horizontal = SpacingTokens.padding.toComposeDp()),
        horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s2.toComposeDp()),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        FamiliarText(lineOf(hold), role = TextRole.Meta, colour = FamiliarTheme.palette.surface.foregroundMuted)
        FamiliarButton(stringResource(R.string.composer_how_to_continue), onClick = { helps = true })
    }
    if (helps) ContinueHelp(hold) { helps = false }
}

@Composable
private fun lineOf(hold: SessionHold): String = when (hold.holder) {
    SessionHolder.Editor -> stringResource(R.string.composer_open_in_editor)
    SessionHolder.OtherProgram -> stringResource(R.string.composer_open_elsewhere, hold.computer)
}

/** The steps that make the session writable here. The line leaves by itself when the session is free. */
@Composable
private fun ContinueHelp(hold: SessionHold, onClose: () -> Unit) {
    val title = hold.title ?: stringResource(R.string.composer_this_session)
    ContentSheet(stringResource(R.string.composer_how_to_continue), onClose) {
        Column(
            modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
                .padding(SpacingTokens.padding.toComposeDp()),
            verticalArrangement = Arrangement.spacedBy(SpacingTokens.s3.toComposeDp()),
        ) {
            FamiliarText(stringResource(firstStep(hold.holder), hold.computer, title))
            FamiliarText(stringResource(secondStep(hold.holder)))
            FamiliarText(stringResource(R.string.composer_continue_step_live))
            FamiliarButton(stringResource(R.string.composer_got_it), onClose, Modifier.align(Alignment.End))
        }
    }
}

@StringRes
private fun firstStep(holder: SessionHolder): Int = when (holder) {
    SessionHolder.Editor -> R.string.composer_continue_step_close_tab
    SessionHolder.OtherProgram -> R.string.composer_continue_step_close_program
}

@StringRes
private fun secondStep(holder: SessionHolder): Int = when (holder) {
    SessionHolder.Editor -> R.string.composer_continue_step_background
    SessionHolder.OtherProgram -> R.string.composer_continue_step_message
}
