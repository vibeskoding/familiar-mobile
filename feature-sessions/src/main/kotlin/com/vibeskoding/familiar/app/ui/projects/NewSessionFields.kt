package com.vibeskoding.familiar.app.ui.projects

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Stable

/** What the person writes for a new session. */
@Stable
internal class NewSessionFields(val prompt: TextFieldState, val name: TextFieldState)
