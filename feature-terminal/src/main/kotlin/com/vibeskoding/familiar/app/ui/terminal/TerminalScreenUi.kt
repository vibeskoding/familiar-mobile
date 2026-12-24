package com.vibeskoding.familiar.app.ui.terminal

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.app.presentation.terminal.PasswordPrompt
import com.vibeskoding.familiar.app.presentation.terminal.TerminalPhase
import com.vibeskoding.familiar.app.presentation.terminal.TerminalTextSize

/** What the terminal view shows around the terminal. */
@Immutable
data class TerminalScreenUi(
    val title: String,
    val phase: TerminalPhase,
    val textSize: TerminalTextSize,
    val isCtrlHeld: Boolean,
    /** A keyboard with real keys is attached, so the row of extra keys gives its place to the terminal (US-041.6). */
    val hasKeyboard: Boolean,
    /** The question the password field answers; without one there is no field. */
    val passwordPrompt: PasswordPrompt?,
)
