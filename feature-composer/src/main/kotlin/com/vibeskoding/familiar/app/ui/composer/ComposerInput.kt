package com.vibeskoding.familiar.app.ui.composer

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.focus.FocusRequester

/** The text of the box, the way to focus it, and whether Enter on a hardware keyboard sends. */
internal class ComposerInput(val text: TextFieldState, val focus: FocusRequester, val enterSends: Boolean)
