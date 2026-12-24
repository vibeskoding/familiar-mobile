package com.vibeskoding.familiar.app.presentation.terminal

/** What the terminal does on the phone itself. Every call follows a tap or a key of the person. */
interface PhoneActions {
    /** The text on the clipboard, or null when there is none. */
    fun clipboardText(): String?

    fun copy(text: String)

    fun openLink(address: String)
}
