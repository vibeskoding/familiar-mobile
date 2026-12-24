package com.vibeskoding.familiar.app.ui.composer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.composer.R
import com.vibeskoding.familiar.app.presentation.composer.ShellRefusal
import com.vibeskoding.familiar.app.presentation.composer.shellRefusal
import com.vibeskoding.familiar.core.compose.OutboxState
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.session.TurnState
import com.vibeskoding.familiar.ui.system.component.Chip
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** Says above the field that its text runs as a command, and where. A tap on the chip makes it a message again. */
@Composable
internal fun ShellHead(computer: String, onLeave: () -> Unit) {
    val leave = stringResource(R.string.composer_shell_leave)
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(top = SpacingTokens.s1.toComposeDp()),
        horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s2.toComposeDp()),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Chip(
            label = stringResource(R.string.composer_shell_chip),
            onClick = onLeave,
            modifier = Modifier.semantics { contentDescription = leave },
            selected = true,
        )
        FamiliarText(
            text = stringResource(R.string.composer_shell_on, computer),
            role = TextRole.Meta,
            colour = FamiliarTheme.palette.surface.foregroundMuted,
        )
    }
}

/** Backspace in the empty field and Esc on a hardware keyboard leave the shell; the text stays (US-174.2). */
internal fun Modifier.leavesShell(field: TextFieldState, onLeave: () -> Unit): Modifier = onPreviewKeyEvent { event ->
    val leaves = event.type == KeyEventType.KeyDown &&
        (event.key == Key.Escape || (event.key == Key.Backspace && field.text.isEmpty()))
    if (leaves) onLeave()
    leaves
}

/** What to know before the command goes, most urgent first: why it cannot, that it has many lines, when it runs. */
@Composable
internal fun shellNotices(outbox: OutboxState, text: CharSequence, computer: String): List<String> {
    val lines = text.trim().lines().size
    return listOfNotNull(
        when (shellRefusal(outbox)) {
            ShellRefusal.Offline -> stringResource(R.string.composer_shell_offline)
            ShellRefusal.Card -> stringResource(R.string.composer_answer_first)
            ShellRefusal.Unknown -> stringResource(R.string.composer_waiting_for_session)
            null -> null
        },
        if (lines > 1) pluralStringResource(R.plurals.composer_shell_lines, lines, lines, computer) else null,
        stringResource(R.string.composer_shell_later).takeIf { outbox.turn == TurnState.Working },
    )
}
