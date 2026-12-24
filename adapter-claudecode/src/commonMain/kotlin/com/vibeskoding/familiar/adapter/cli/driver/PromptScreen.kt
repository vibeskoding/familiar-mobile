package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.core.driver.SessionMode
import com.vibeskoding.familiar.core.terminal.CellTone
import com.vibeskoding.familiar.core.terminal.TerminalScreen

private const val RULE = "─"
private const val POINTER = "❯"

/** Rows the CLI draws under its message box: mode, hints and the list of running agents. */
private const val MAX_FOOTER_ROWS = 12
private const val MIN_RULE_COLUMNS = 20

/** The mode line is one of the last rows with text. */
private const val MODE_ROWS = 3

/** How the two recorded hints begin. A person can type the same words, so the drawing decides as well. */
private val HINT_START = Regex("""^(?:Try "|Press up )""")
private val QUESTION = Regex(
    """\b(?:Do|Would) you (?:want|trust|like)\b|\besc to (?:cancel|close|go back)\b|""" +
        """\benter to (?:select|confirm)\b|^\s*❯\s*\d+\.\s""",
    RegexOption.IGNORE_CASE,
)

/** The footer of a running turn. */
private val WORKING_FOOTER = Regex("""\besc to interrupt\b""", RegexOption.IGNORE_CASE)

/** The status line of a running turn: a mark in the first column, what it does, and its time or its key in brackets. */
private val WORKING_STATUS =
    Regex("""^[^\w\s] \S.*…\s*\((?:\d+[hms]\b|.*\besc to interrupt\b)""", RegexOption.IGNORE_CASE)
private val MODE_LINE =
    Regex("""^\s*(?:⏵⏵|⏸)\s+(bypass permissions|auto mode|manual mode|accept edits|plan mode) on\b""")
private val MODE_WORDS = mapOf(
    "bypass permissions" to SessionMode.Bypass,
    "auto mode" to SessionMode.Auto,
    "manual mode" to SessionMode.AskFirst,
    "accept edits" to SessionMode.EditFreely,
    "plan mode" to SessionMode.PlanOnly,
)

/**
 * The screen of a session that waits for a message: the only screen where text may be typed. [draft] is what the
 * message box holds, with its line breaks and runs of blanks as one blank.
 */
internal data class PromptScreen(val draft: String, val isWorking: Boolean, val mode: SessionMode?)

/**
 * The message box of the CLI (layout seen on 2.1.348 and 2.1.357), or null for every other screen.
 *
 * It is the last two rules of the screen, drawn from the first column, with the pointer in the first column of the row
 * between. A permission, plan, question or trust dialog takes the place of the box and has its pointer further right,
 * and text of the conversation is indented, so neither can look like it. A question under the box also counts as a
 * dialog. O(cells).
 */
internal fun promptScreenOf(drawn: TerminalScreen): PromptScreen? {
    val screen = drawn.withoutSidePane()
    val (top, bottom) = screen.boxRules() ?: return null
    val below = screen.rows.drop(bottom + 1).map { it.text }.filter { it.isNotEmpty() }
    val isDialog = below.size > MAX_FOOTER_ROWS || below.any { QUESTION.containsMatchIn(it) }
    return if (isDialog) null else screen.promptIn(top, bottom, below)
}

private fun TerminalScreen.promptIn(top: Int, bottom: Int, below: List<String>) = PromptScreen(
    draft = draftBetween(top, bottom),
    isWorking = below.any { WORKING_FOOTER.containsMatchIn(it) } ||
        rows.take(top).any { WORKING_STATUS.containsMatchIn(it.text) },
    mode = below.takeLast(MODE_ROWS).firstNotNullOfOrNull(::modeOf),
)

/** The rows of the two rules around the message box, or null when the last two rules are not that. */
internal fun TerminalScreen.boxRules(): Pair<Int, Int>? {
    val rules = rows.indices.filter(::isRule).takeLast(2)
    val top = rules.firstOrNull()?.takeIf { rules.size == 2 } ?: return null
    val bottom = rules.last()
    val isBox = bottom > top + 1 && rows[top + 1].text.startsWith(POINTER) && isWholeRule(bottom)
    return if (isBox) top to bottom else null
}

private fun modeOf(line: String): SessionMode? = MODE_LINE.find(line)?.let { MODE_WORDS[it.groupValues[1]] }

private fun TerminalScreen.isRule(row: Int): Boolean =
    (0 until minOf(MIN_RULE_COLUMNS, columns)).all { rows[row].glyph(it) == RULE }

private fun TerminalScreen.isWholeRule(row: Int): Boolean = (0 until columns).all { rows[row].glyph(it) == RULE }

private fun TerminalScreen.draftBetween(top: Int, bottom: Int): String {
    val lines = (top + 1 until bottom).map { rows[it].text }
    val text = flat((listOf(lines.first().removePrefix(POINTER)) + lines.drop(1)).joinToString(" "))
    val isHint = isSecondary(top + 1) || (HINT_START.containsMatchIn(text) && isCursorOnFirst(top + 1))
    return if (isHint) "" else text
}

/** True when the cursor stands on the first character after the pointer; behind typed text it stands at the end. */
private fun TerminalScreen.isCursorOnFirst(row: Int): Boolean {
    val first = (1 until columns).firstOrNull { rows[row].glyph(it).isNotBlank() } ?: return false
    return rows[row].hasBackground(first) || (isCursorVisible && cursorRow == row && cursorColumn == first)
}

/** True when the row shows only secondary text after its pointer: a hint of the CLI, not typed text. */
private fun TerminalScreen.isSecondary(row: Int): Boolean {
    val typed = (1 until columns).filter { rows[row].glyph(it).isNotBlank() }
    // The cursor stands on the first character of a hint and gives it its own colours.
    return typed.size > 1 && typed.drop(1).all { rows[row].tone(it) == CellTone.Grey }
}

/** [text] with every run of blanks and line ends as one blank. O(n). */
internal fun flat(text: String): String = text.split(BLANKS).filter { it.isNotEmpty() }.joinToString(" ")

private val BLANKS = Regex("""\s+""")
