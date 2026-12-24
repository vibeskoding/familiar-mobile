package com.vibeskoding.familiar.core.compose

private val lineBreaks = Regex("\r\n?|\u2028|\u2029")

// C0 except tab and line feed, DEL, C1, and the marks that embed, override or isolate a text direction.
private val hiddenControls = Regex("[\u0000-\u0008\u000B\u000C\u000E-\u001F\u007F-\u009F\u202A-\u202E\u2066-\u2069]")

private val detachCommands = setOf("/exit", "/quit")

/**
 * What is sent of the text in the message box: one kind of line break, no invisible control characters, and no blank
 * edge. Everything else, such as emoji joiners and right-to-left letters, stays as it is. O(length).
 */
public fun promptText(typed: CharSequence): String = typed.replace(lineBreaks, "\n").replace(hiddenControls, "").trim()

/** The mark of a shell command, also as the full-width form an East Asian keyboard types. */
private val shellMarks = setOf('!', '\uFF01')

/**
 * True for a text the computer would run as a shell command instead of reading it (US-174). Only [PromptKind.Shell] may
 * be typed with this mark, so such a text is never sent as a message. Characters nobody can see, such as a zero width
 * space or a byte order mark, do not hide the mark: the computer may drop them. O(length).
 */
public fun readsAsShellCommand(text: String): Boolean = text.firstOrNull { !it.isInvisible() } in shellMarks

private fun Char.isInvisible(): Boolean =
    isWhitespace() || category == CharCategory.FORMAT || category == CharCategory.CONTROL

/** `/exit` and `/quit` leave the session running (US-175); any other text, also `/exit now`, is a message. */
public fun isDetachCommand(text: String): Boolean = text in detachCommands
