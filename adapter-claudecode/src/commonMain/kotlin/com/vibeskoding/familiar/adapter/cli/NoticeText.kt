package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.transcript.NoticeVariant

/**
 * The words of a line the program wrote in the person's name, without its tags (US-189.2): the summary of a task, a
 * command with its arguments, or what a command printed. A task or command without them stays as written, so nothing is
 * shown as empty that says something. O(length).
 */
internal fun noticeText(variant: NoticeVariant, raw: String): String = when (variant) {
    NoticeVariant.Task -> tagged(raw, "summary") ?: raw

    NoticeVariant.Command -> commandOf(raw) ?: raw

    NoticeVariant.Output -> listOfNotNull(tagged(raw, "local-command-stdout"), tagged(raw, "local-command-stderr"))
        .filter(String::isNotEmpty)
        .joinToString("\n")
}

private fun commandOf(raw: String): String? {
    val name = tagged(raw, "command-name") ?: tagged(raw, "command-message")?.let { "/$it" }
    return name?.let { listOfNotNull(it, tagged(raw, "command-args")).filter(String::isNotEmpty).joinToString(" ") }
}

/** What stands between the first `<name>` and its closer, without the white space around it; else `null`. */
private fun tagged(text: String, name: String): String? {
    val opener = "<$name>"
    val start = text.indexOf(opener)
    if (start < 0) return null
    val end = text.indexOf("</$name>", start + opener.length)
    return if (end < 0) null else text.substring(start + opener.length, end).trim()
}
