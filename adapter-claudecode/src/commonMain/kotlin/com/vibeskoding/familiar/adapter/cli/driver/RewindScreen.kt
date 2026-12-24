package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.core.driver.RewindScope
import com.vibeskoding.familiar.core.terminal.TerminalScreen

private val DIALOG_TITLE = Regex("""^\s*Rewind$""")
private val LIST_TITLE = Regex("""^\s*Restore .*to the point before…""")
private val CONFIRM_TITLE = Regex("""^\s*Restore .*to the point before you sent this message""")
private const val LIST_FOOTER = "esc to cancel"
private const val CONFIRM_FOOTER = "esc to go back"
private const val RESTORING = "Restoring…"
private val CURSOR_ROW = Regex("""^\s*❯ (.*)$""")
private val QUOTE_ROW = Regex("""^\s*│ (.*)$""")
private val AGE = Regex("""^\(.* ago\)$""")
private val OPTION_ROW =
    Regex("""^\s*❯?\s*([1-9])\. (Restore code and conversation|Restore conversation|Restore code)$""")
private val SCOPES = mapOf(
    "Restore code and conversation" to RewindScope.CodeAndConversation,
    "Restore conversation" to RewindScope.Conversation,
    "Restore code" to RewindScope.Code,
)

/** A choice of a permission or trust question; the Rewind dialog has none. */
private val YES_OR_NO_ROW = Regex("""^\s*(?:❯\s*)?[1-9]\.\s+(?:Yes|No)\b""")
private val PASTE_WRAPPER = Regex("""^</?pasted_content\b[^>]*>$""")
private const val CUT = "…"

/** The Rewind dialog of the CLI, as seen on 2.1.348 and 2.1.357. */
internal sealed interface RewindScreen {
    /** The list of prompts. [cursor] is the row it stands on; [body] differs after every move. */
    data class PromptList(val cursor: String, val body: List<String>) : RewindScreen

    /** The question what to restore: the prompt as it is quoted, and the number of each choice offered. */
    data class Confirmation(val quote: String, val choices: Map<RewindScope, Char>) : RewindScreen

    /** The dialog in a form that is not known, or being drawn. */
    data object Other : RewindScreen

    /** Files or the conversation are being restored. */
    data object Restoring : RewindScreen
}

/**
 * The dialog on [screen], or null when it is not open. The conversation can print the same words above a real question,
 * so only what ends the screen counts: the last title, with its footer as the last row with text and one pointer under
 * it, and no message box and no choice of Yes or No anywhere. O(cells).
 */
internal fun rewindScreenOf(screen: TerminalScreen): RewindScreen? {
    val shown = screen.withoutSidePane()
    val lines = shown.rows.map { it.text }
    val body = lines.after(DIALOG_TITLE).orEmpty()
    return when {
        shown.boxRules() != null || lines.any(YES_OR_NO_ROW::containsMatchIn) -> null
        lines.any { RESTORING in it } -> RewindScreen.Restoring
        !body.endsWithRow(LIST_FOOTER) && !body.endsWithRow(CONFIRM_FOOTER) -> null
        body.count(CURSOR_ROW::containsMatchIn) > 1 -> null
        else -> confirmationOf(body) ?: listOf(body) ?: RewindScreen.Other
    }
}

private fun listOf(lines: List<String>): RewindScreen.PromptList? {
    val body = lines.after(LIST_TITLE)?.takeIf { it.endsWithRow(LIST_FOOTER) } ?: return null
    val cursors = body.mapNotNull { CURSOR_ROW.find(it)?.groupValues?.get(1)?.trim() }
    return cursors.singleOrNull()?.let { RewindScreen.PromptList(it, body) }
}

private fun confirmationOf(lines: List<String>): RewindScreen.Confirmation? {
    val body = lines.after(CONFIRM_TITLE)?.takeIf { it.endsWithRow(CONFIRM_FOOTER) } ?: return null
    val quote = body.mapNotNull { QUOTE_ROW.find(it)?.groupValues?.get(1)?.trim() }.filterNot(AGE::matches)
    val options = body.mapNotNull(OPTION_ROW::find)
        .mapNotNull { found -> SCOPES[found.groupValues[2]]?.let { it to found.groupValues[1].single() } }
    // Two rows with one label or one number are not a dialog that was recorded.
    val choices = options.toMap()
    val isPlain = choices.size == options.size && choices.values.toSet().size == options.size
    val isPointed = body.singleOrNull(CURSOR_ROW::containsMatchIn)?.let(OPTION_ROW::containsMatchIn) == true
    return if (quote.isEmpty() || !isPlain || !isPointed) {
        null
    } else {
        RewindScreen.Confirmation(quote.joinToString(" "), choices)
    }
}

private fun List<String>.after(title: Regex): List<String>? =
    indexOfLast { title.containsMatchIn(it) }.takeIf { it >= 0 }?.let { drop(it + 1) }

private fun List<String>.endsWithRow(footer: String): Boolean = footer in lastOrNull { it.isNotEmpty() }.orEmpty()

private fun linesOf(prompt: String): Sequence<String> =
    prompt.lineSequence().map(::flat).filter { it.isNotEmpty() && !PASTE_WRAPPER.matches(it) }

/** The first line of a prompt as the list shows it, without the wrapper the CLI puts around a paste. O(n). */
internal fun firstLineOf(prompt: String): String = linesOf(prompt).firstOrNull().orEmpty()

/** True when [quote] is the start of [prompt]. Blanks do not count, because the CLI wraps the quote. O(n). */
internal fun isQuoteOf(quote: String, prompt: String): Boolean {
    val kept = withoutBlanks(quote.trim().removeSuffix(CUT))
    return kept.isNotEmpty() && withoutBlanks(linesOf(prompt).joinToString("")).startsWith(kept)
}

internal fun withoutBlanks(text: String): String = text.filterNot { it.isWhitespace() }

/** True when the row [shown], which the CLI may have cut, can be the prompt that starts with [firstLine]. */
internal fun isRowOf(shown: String, firstLine: String): Boolean {
    val row = flat(shown)
    val kept = row.removeSuffix(CUT).trim()
    return kept.isNotEmpty() && if (row.endsWith(CUT)) firstLine.startsWith(kept) else firstLine == row
}
