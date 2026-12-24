package com.vibeskoding.familiar.core.terminal

/** A key the phone's own keyboard does not have. */
public enum class TerminalKey { Escape, Tab, BackTab, Up, Down, Left, Right, PageUp, PageDown }

/** What the terminal view does by itself instead of typing it. */
public enum class TerminalShortcut { Copy, Paste, LargerText, SmallerText }

/** One key press: the character on the key ([symbol], null for a key without one) and the keys held with it. */
public data class KeyChord(
    val symbol: Char?,
    val isCtrl: Boolean = false,
    val isShift: Boolean = false,
    val isAlt: Boolean = false,
)

/** Who gets a key press while the terminal has the focus. */
public sealed interface KeyRoute {
    /** The program on the computer. */
    public data object Program : KeyRoute

    /** The app: it does [shortcut], or nothing when the chord has no meaning there. It is never typed. */
    public data class App(val shortcut: TerminalShortcut?) : KeyRoute
}

private val SHORTCUTS = mapOf(
    'c' to TerminalShortcut.Copy,
    'v' to TerminalShortcut.Paste,
    '=' to TerminalShortcut.LargerText,
    '+' to TerminalShortcut.LargerText,
    '-' to TerminalShortcut.SmallerText,
    '_' to TerminalShortcut.SmallerText,
)

/**
 * Every key goes to the program, Escape, Ctrl+F and Ctrl+P included; only Ctrl+Shift with a key is the app's
 * (US-041.7). With Alt as well it is a character of some keyboard layouts, so it is typed.
 */
public fun routeOf(chord: KeyChord): KeyRoute = if (chord.isCtrl && chord.isShift && !chord.isAlt) {
    KeyRoute.App(chord.symbol?.lowercaseChar()?.let(SHORTCUTS::get))
} else {
    KeyRoute.Program
}
