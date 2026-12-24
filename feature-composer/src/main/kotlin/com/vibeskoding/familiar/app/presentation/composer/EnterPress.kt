package com.vibeskoding.familiar.app.presentation.composer

/** An Enter key press on a hardware keyboard. */
internal data class EnterPress(val shift: Boolean, val ctrlOrMeta: Boolean, val composing: Boolean)

/**
 * Whether an Enter press sends (DEC-64). Enter sends and Shift+Enter makes a new line; with [enterSends] off, Enter
 * makes the new line and Shift, Ctrl or Meta with Enter sends. While a word is being composed, Enter belongs to it.
 */
internal fun EnterPress.sends(enterSends: Boolean): Boolean = when {
    composing -> false
    enterSends -> !shift
    else -> shift || ctrlOrMeta
}
