package com.vibeskoding.familiar.app.ui.composer

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.focus.FocusRequester
import com.vibeskoding.familiar.app.presentation.composer.BoxKind
import com.vibeskoding.familiar.core.driver.SessionMode

/**
 * The text of the box, the way to focus it, whether Enter on a hardware keyboard sends, and the [mode] of the session
 * when it is known. [shell] is set while the text is a command.
 */
internal class ComposerInput(
    val text: TextFieldState,
    val focus: FocusRequester,
    val enterSends: Boolean,
    val mode: SessionMode?,
    val shell: ShellBox? = null,
) {
    val kind: BoxKind get() = if (shell == null) BoxKind.Message else BoxKind.Shell
}

/** The box as a command line of [computer]; [onLeave] makes its text a message again. */
internal class ShellBox(val computer: String, val onLeave: () -> Unit)
