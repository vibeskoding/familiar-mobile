package com.vibeskoding.familiar.core.compose

import com.vibeskoding.familiar.core.digest.DEFAULT_IGNORABLE
import com.vibeskoding.familiar.core.digest.codePointAtUnit
import com.vibeskoding.familiar.core.digest.unitsOf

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
public fun readsAsShellCommand(text: String): Boolean = text.getOrNull(firstVisible(text)) in shellMarks

private val sideQuestion = Regex("""/btw(?![\w-])""", RegexOption.IGNORE_CASE)

/**
 * True for a side question (US-151). Typed into the session it would be a message of the conversation with every tool
 * allowed, so it is never sent there. As with the mark of a command, invisible characters hide nothing. O(length).
 */
public fun isSideQuestion(text: String): Boolean = sideQuestion.matchesAt(text, firstVisible(text))

/** Why a text is never typed into a session as a message. */
public enum class PromptBar { ShellCommand, SideQuestion }

/** What keeps [text] from being sent as a message, or null. O(length). */
public fun barOf(text: String): PromptBar? = when {
    readsAsShellCommand(text) -> PromptBar.ShellCommand
    isSideQuestion(text) -> PromptBar.SideQuestion
    else -> null
}

/** [text] without the characters nobody can see and without blank edges; blanks inside stay. O(n log r). */
internal fun seenPart(text: String): String {
    val seen = StringBuilder(text.length)
    var index = 0
    while (index < text.length) {
        val codePoint = text.codePointAtUnit(index)
        val units = unitsOf(codePoint)
        val isBlank = units == 1 && text[index].isWhitespace()
        if (isBlank || !isInvisible(codePoint)) seen.append(text, index, index + units)
        index += units
    }
    return seen.toString().trim()
}

/** Where the first character a person can see begins, or the length of [text]. By code point. O(n log r). */
private fun firstVisible(text: String): Int {
    var index = 0
    while (index < text.length && isInvisible(text.codePointAtUnit(index))) {
        index += unitsOf(text.codePointAtUnit(index))
    }
    return index
}

/** A blank, a control, a format character, or one Unicode says to draw nothing for, in any plane. */
private fun isInvisible(codePoint: Int): Boolean =
    codePoint in DEFAULT_IGNORABLE || (codePoint <= Char.MAX_VALUE.code && isUnseen(codePoint.toChar()))

private fun isUnseen(mark: Char): Boolean =
    mark.isWhitespace() || mark.category == CharCategory.FORMAT || mark.category == CharCategory.CONTROL

/** `/exit` and `/quit` leave the session running (US-175); any other text, also `/exit now`, is a message. */
public fun isDetachCommand(text: String): Boolean = text in detachCommands
