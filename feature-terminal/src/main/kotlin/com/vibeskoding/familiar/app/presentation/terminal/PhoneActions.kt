package com.vibeskoding.familiar.app.presentation.terminal

/** What the terminal does on the phone itself. Every call follows a tap or a key of the person. */
interface PhoneActions {
    /** The text on the clipboard, or null when there is none. */
    fun clipboardText(): String?

    /** Puts [text] on the clipboard; false when it did not work. */
    fun copy(text: String): Boolean

    /** Opens [address] in the browser; false when no app can. */
    fun openLink(address: String): Boolean
}
