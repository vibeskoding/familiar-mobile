package com.vibeskoding.familiar.app.ui.composer

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.focus.FocusRequester
import com.vibeskoding.familiar.core.driver.SessionMode

/**
 * The text of the box, the way to focus it, whether Enter on a hardware keyboard sends, and the [mode] of the session
 * when it is known.
 */
internal class ComposerInput(
    val text: TextFieldState,
    val focus: FocusRequester,
    val enterSends: Boolean,
    val mode: SessionMode?,
)
