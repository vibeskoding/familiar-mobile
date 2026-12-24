package com.vibeskoding.familiar.app.ui.composer

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer

/**
 * Turns the box into a shell box when a text that starts with `!` is typed or pasted into it while it is empty, and
 * takes that one mark out (US-174.1). A text the app puts in does not pass here.
 */
internal class ShellTrigger(private val onShell: () -> Unit) : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        if (originalText.isNotEmpty() || length == 0 || charAt(0) != SHELL_MARK) return
        replace(0, 1, "")
        onShell()
    }
}

private const val SHELL_MARK = '!'
