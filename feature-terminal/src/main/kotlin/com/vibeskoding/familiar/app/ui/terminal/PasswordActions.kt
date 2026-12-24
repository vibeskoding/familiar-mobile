package com.vibeskoding.familiar.app.ui.terminal

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.app.presentation.terminal.PasswordPrompt

/** What becomes of the field of a prompt: the password goes to the program, or the person types without the field. */
@Immutable
class PasswordActions(val onSubmit: (PasswordPrompt, CharSequence) -> Unit, val onClose: (PasswordPrompt) -> Unit)
