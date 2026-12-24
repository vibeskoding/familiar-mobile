package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.core.terminal.TerminalScreen
import com.vibeskoding.familiar.host.terminal.FolderTrust

private val TRUST_QUESTION = Regex("""\b(?:do you trust|one you trust)\b""", RegexOption.IGNORE_CASE)
private val YES = Regex("""^\s*(❯\s*)?1\.\s+Yes\b""")
private val NO = Regex("""^\s*(❯\s*)?2\.\s+No, exit\b""")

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

private fun TerminalScreen.asksForTrust(): Boolean {
    val lines = withoutSidePane().rows.map { it.text }
    val first = lines.indexOfLast { YES.containsMatchIn(it) }
    val answers = listOfNotNull(YES.find(lines.getOrElse(first) { "" }), NO.find(lines.getOrElse(first + 1) { "" }))
    val isPointed = answers.count { it.groups[1] != null } == 1
    return answers.size == 2 && isPointed && TRUST_QUESTION.containsMatchIn(flat(lines.take(first).joinToString(" ")))
}
