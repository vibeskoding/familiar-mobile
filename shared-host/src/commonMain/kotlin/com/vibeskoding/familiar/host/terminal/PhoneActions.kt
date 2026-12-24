package com.vibeskoding.familiar.host.terminal

/** What the terminal does on the phone itself. Every call follows a tap or a key of the person. */
public interface PhoneActions {
    /** The text on the clipboard, or null when there is none. */
    public fun clipboardText(): String?

    /** Puts [text] on the clipboard; false when it did not work. */
    public fun copy(text: String): Boolean

    /** Opens [address] in the browser; false when no app can. */
    public fun openLink(address: String): Boolean
}
