package com.vibeskoding.familiar.app.presentation.terminal

import com.vibeskoding.familiar.core.terminal.withoutControls
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update

private const val ENTER = '\r'

/**
 * The password field of a terminal: it is open while [shown] has an open prompt, and [type] writes to the program for
 * as long as it still asks that question (US-042).
 */
class TerminalPassword internal constructor(
    private val shown: MutableStateFlow<TerminalUi>,
    private val type: (ByteArray, PasswordPrompt) -> Unit,
) {
    /**
     * Types [password] and the one Enter key as the answer to [prompt], the question the person saw. When that is no
     * longer the open one, the password is dropped: it must never answer a question nobody read. A control character
     * is a key and no part of a password, so none is typed. The password is kept nowhere.
     */
    fun submit(prompt: PasswordPrompt, password: CharSequence) {
        // One atomic step decides and closes, so a second tap or a newer prompt finds nothing to answer.
        val before = shown.getAndUpdate { it.answered(prompt) }
        if (before.openPrompt == prompt) type("${withoutControls(password)}$ENTER".encodeToByteArray(), prompt)
    }

    /** The person is done with the field of [prompt], or types without it. The same prompt does not open it again. */
    fun close(prompt: PasswordPrompt) = shown.update { it.answered(prompt) }
}
