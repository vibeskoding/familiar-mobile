package com.vibeskoding.familiar.core.render

/** [raw] as [visibleText], and on one line: a tab and a line feed are escapes too. For a link or a path. */
public fun oneLineText(raw: String): String = visibleText(raw).text.replace("\t", "\\u0009").replace("\n", "\\u000A")

/**
 * [text] as it is copied: lines and tabs stay, a line may end as Windows ends it, and every other control character is
 * an escape, so that a paste into a terminal carries no key and no command of its own. O(length).
 */
public fun pasteSafe(text: String): String {
    val lines = text.replace("\r\n", "\n")
    if (lines.none(::isPasteControl)) return lines
    return buildString {
        lines.forEach { if (isPasteControl(it)) append(escapeOf(it.code)) else append(it) }
    }
}

private fun isPasteControl(character: Char): Boolean =
    character.isISOControl() && character != '\n' && character != '\t'
