package com.vibeskoding.familiar.app.ui.composer

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vibeskoding.familiar.app.composer.R
import com.vibeskoding.familiar.app.presentation.composer.CommandPresenter
import com.vibeskoding.familiar.core.compose.BareCommand
import com.vibeskoding.familiar.core.compose.CommandTarget
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText

/**
 * What a bare command opens on the phone (US-226): the place that answers it, else one sentence why it stays on the
 * computer. [showContext] is null where the numbers of the context cannot be shown.
 */
@Composable
internal fun CommandAnswer(commands: CommandPresenter, places: ComposerPlaces, showContext: (() -> Unit)?) {
    val asked by commands.asked.collectAsStateWithLifecycle()
    val command = asked ?: return
    val explain = @Composable { CommandSheet(command, commands::close, places.terminal) }
    when (command.target) {
        CommandTarget.Model, CommandTarget.Effort -> ModelSheet(commands::close) {
            commands.close()
            commands.type(it)
        }

        CommandTarget.Sessions -> Go(command, commands, places.sessions)

        CommandTarget.Context -> if (showContext == null) explain() else Go(command, commands, showContext)

        CommandTarget.NotOnPhone, CommandTarget.Account, CommandTarget.Install, CommandTarget.Display,
        CommandTarget.TerminalScreen,
        -> explain()
    }
}

/** Closes [command] and opens [place], once. */
@Composable
private fun Go(command: BareCommand, commands: CommandPresenter, place: () -> Unit) {
    LaunchedEffect(command) {
        commands.close()
        place()
    }
}

@Composable
private fun CommandSheet(command: BareCommand, onClose: () -> Unit, onTerminal: () -> Unit) {
    ScrollingSheet("/" + command.name, onClose) { Explanation(command.target, onClose, onTerminal) }
}

@Composable
private fun ColumnScope.Explanation(target: CommandTarget, onClose: () -> Unit, onTerminal: () -> Unit) {
    FamiliarText(stringResource(whyText(target)))
    FamiliarButton(
        label = stringResource(R.string.composer_open_terminal),
        onClick = {
            onClose()
            onTerminal()
        },
        modifier = Modifier.align(Alignment.End),
    )
}

@StringRes
private fun whyText(target: CommandTarget): Int = when (target) {
    CommandTarget.Context -> R.string.composer_command_context_unknown

    CommandTarget.Sessions, CommandTarget.Model, CommandTarget.Effort, CommandTarget.NotOnPhone ->
        R.string.composer_command_not_on_phone

    CommandTarget.Account -> R.string.composer_command_account

    CommandTarget.Install -> R.string.composer_command_install

    CommandTarget.Display -> R.string.composer_command_display

    CommandTarget.TerminalScreen -> R.string.composer_command_screen
}
