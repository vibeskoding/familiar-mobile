package com.vibeskoding.familiar.app.ui.terminal

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.presentation.terminal.TerminalPhase
import com.vibeskoding.familiar.app.presentation.terminal.TerminalProblem
import com.vibeskoding.familiar.app.presentation.terminal.TerminalQuestion
import com.vibeskoding.familiar.app.terminal.R
import com.vibeskoding.familiar.core.design.ControlTokens
import com.vibeskoding.familiar.core.design.Dp
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.layout.WidthClass
import com.vibeskoding.familiar.core.render.visibleText
import com.vibeskoding.familiar.core.terminal.TerminalTokens
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.ConfirmDialog
import com.vibeskoding.familiar.ui.system.component.ConfirmTexts
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.currentWidthClass
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** The terminal view: its bar, the [terminal] from edge to edge, what is wrong with it, and the extra keys. */
@Composable
fun TerminalScreen(
    ui: TerminalScreenUi,
    places: TerminalPlaces,
    actions: TerminalActions,
    password: PasswordActions,
    modifier: Modifier = Modifier,
    width: WidthClass = currentWidthClass(),
    terminal: @Composable (Modifier) -> Unit,
) {
    val keyRow = if (ui.hasKeyboard) Dp.of(0) else TerminalTokens.keyRow
    Column(modifier.fillMaxSize()) {
        TerminalBar(ui.title, width, places, terminalMenu(ui.textSize, actions))
        StatusLine(ui.phase, actions.onAgain)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            terminal(Modifier.fillMaxSize().padding(bottom = keyRow.toComposeDp()))
            if (!ui.hasKeyboard) {
                ExtraKeys(ui.isCtrlHeld, actions.onKey, actions.onCtrl, Modifier.align(Alignment.BottomCenter))
            }
        }
        ui.passwordPrompt?.let { PasswordField(it, password) }
    }
}

/** The state of the terminal and the one thing to do about it; nothing while it works. What was drawn stays below. */
@Composable
private fun StatusLine(phase: TerminalPhase, onAgain: () -> Unit) {
    val text = phase.text() ?: return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(FamiliarTheme.palette.surface.surfaceVariant.toColor())
            .heightIn(min = ControlTokens.hitTouch.toComposeDp())
            .padding(SpacingTokens.s4.toComposeDp(), SpacingTokens.rowPad.toComposeDp())
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s3.toComposeDp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FamiliarText(stringResource(text), Modifier.weight(1f))
        phase.action()?.let { FamiliarButton(stringResource(it), onAgain) }
    }
}

@StringRes
private fun TerminalPhase.text(): Int? = when (this) {
    TerminalPhase.Live -> null
    TerminalPhase.Starting -> R.string.terminal_starting
    TerminalPhase.Attaching -> R.string.terminal_attaching
    TerminalPhase.Reconnecting -> R.string.terminal_reconnecting
    TerminalPhase.Offline -> R.string.terminal_offline
    TerminalPhase.Ended -> R.string.terminal_ended
    is TerminalPhase.Refused -> problem.text()
}

@StringRes
private fun TerminalProblem.text(): Int = when (this) {
    TerminalProblem.HeldElsewhere -> R.string.terminal_held_elsewhere
    TerminalProblem.NotRunning -> R.string.terminal_not_running
    TerminalProblem.Failed -> R.string.terminal_failed
    TerminalProblem.FolderGone -> R.string.terminal_folder_gone
    TerminalProblem.CopyRemoved -> R.string.terminal_copy_removed
    TerminalProblem.CopyKept -> R.string.terminal_copy_kept
    TerminalProblem.NotStarted -> R.string.terminal_not_started
}

@StringRes
private fun TerminalPhase.action(): Int? = when (this) {
    TerminalPhase.Live, TerminalPhase.Starting, TerminalPhase.Attaching, TerminalPhase.Reconnecting -> null

    TerminalPhase.Offline -> R.string.terminal_connect

    TerminalPhase.Ended -> R.string.terminal_attach_again

    is TerminalPhase.Refused ->
        if (problem == TerminalProblem.NotRunning) R.string.terminal_start else R.string.terminal_try_again
}

/** Asks what the computer may do on the phone. The whole text is shown, with its hidden characters made visible. */
@Composable
fun TerminalQuestionDialog(question: TerminalQuestion, onAllow: () -> Unit, onDismiss: () -> Unit) {
    val texts = when (question) {
        is TerminalQuestion.CopyText -> ConfirmTexts(
            title = stringResource(R.string.terminal_copy_title),
            body = visibleText(question.text).text,
            confirm = stringResource(R.string.terminal_copy_confirm),
        )

        is TerminalQuestion.OpenLink -> ConfirmTexts(
            title = stringResource(R.string.terminal_link_title),
            body = question.address,
            confirm = stringResource(R.string.terminal_link_confirm),
        )
    }
    ConfirmDialog(texts, onConfirm = onAllow, onCancel = onDismiss, weight = ButtonWeight.Primary)
}
