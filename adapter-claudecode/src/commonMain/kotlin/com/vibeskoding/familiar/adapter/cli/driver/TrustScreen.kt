package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.core.terminal.TerminalScreen
import com.vibeskoding.familiar.host.terminal.FolderTrust

private val TRUST_QUESTION = Regex("""\b(?:do you trust|one you trust)\b""", RegexOption.IGNORE_CASE)
private val YES = Regex("""^\s*(❯\s*)?1\.\s+Yes\b""")
private val NO = Regex("""^\s*(❯\s*)?2\.\s+No, exit\b""")
private val CONVERSATION_MARKS = listOf("●", "⏺")
private const val MESSAGE_MARK = "❯"

/**
 * Whether the CLI asks to trust the folder. That dialog stands where the message box would be: its question, then
 * "Yes" and "No, exit" one below the other with the pointer at one of them. No other dialog offers to leave the
 * program, so a conversation that only talks about trust is not taken for it. Not recorded on the real CLI yet
 * (SPK-56): a dialog that looks different is [FolderTrust.Unknown], and the terminal then shows it without a word from
 * the app. O(cells).
 */
internal fun folderTrustOf(screen: TerminalScreen): FolderTrust = when {
    promptScreenOf(screen) != null -> FolderTrust.Settled
    screen.asksForTrust() -> FolderTrust.Asked
    else -> FolderTrust.Unknown
}

/**
 * [folderTrustOf] for the terminal of a session, where a question under a conversation can be one of the model in any
 * words: a session that shows a conversation works in its folder already. O(cells).
 */
internal fun sessionTrustOf(screen: TerminalScreen): FolderTrust =
    if (screen.showsConversation()) FolderTrust.Settled else folderTrustOf(screen)

/**
 * True when a row is a reply or a tool of the CLI, or a message of the person.
 */
private fun TerminalScreen.showsConversation(): Boolean = rows.any { row ->
    CONVERSATION_MARKS.any(row.text::startsWith) || (row.text.startsWith(MESSAGE_MARK) && row.hasBackground(0))
}

private fun TerminalScreen.asksForTrust(): Boolean {
    val lines = withoutSidePane().rows.map { it.text }
    val first = lines.indexOfLast { YES.containsMatchIn(it) }
    val answers = listOfNotNull(YES.find(lines.getOrElse(first) { "" }), NO.find(lines.getOrElse(first + 1) { "" }))
    val isPointed = answers.count { it.groups[1] != null } == 1
    return answers.size == 2 && isPointed && TRUST_QUESTION.containsMatchIn(flat(lines.take(first).joinToString(" ")))
}
