package com.vibeskoding.familiar.app.presentation.terminal

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

private const val ENTER = '\r'

/** The password field of a terminal: it is open while [shown] says so, and [type] writes to the program (US-042). */
class TerminalPassword internal constructor(
    private val shown: MutableStateFlow<TerminalUi>,
    private val type: (ByteArray) -> Unit,
) {
    /** Types [password] and the Enter key; it goes to the program and is kept nowhere. */
    fun submit(password: CharSequence) {
        close()
        type("$password$ENTER".encodeToByteArray())
    }

    /** The person is done with the field, or types without it. The same prompt does not open it again. */
    fun close() = shown.update { it.answered() }
}
