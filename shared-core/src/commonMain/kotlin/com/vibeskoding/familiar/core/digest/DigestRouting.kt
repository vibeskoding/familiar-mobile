package com.vibeskoding.familiar.core.digest

import com.vibeskoding.familiar.core.text.isJsSpace
import com.vibeskoding.familiar.core.text.skipJsSpace

/**
 * A label longer than this many UTF-16 code units goes to the composer for the user to read before it is sent. It is a
 * reading threshold (about three lines at a narrow width), not a limit: a label is never cut or refused.
 */
public const val REVIEW_LABEL_UNITS: Int = 200

private const val IMAGE_TOKEN = "[Image #"

/**
 * True when the text of an option must go to the composer for the user to read and send, never at once: the label is
 * longer than [REVIEW_LABEL_UNITS], holds a line feed, holds an `@` mention token (an `@` at the start or after a
 * character
 * that is not a letter, a number, `_` or `.`, followed by a character that is not white space: `yes,@file`, `(@file)`
 * and `"@file"` count, `user@host` and `a@b.com` do not), holds the token `[Image #n]`, or starts, after white space,
 * with `/` (a slash command) or `!` (a shell line). The CLI reads those as commands, file attachments or shell lines.
 *
 * Time O(n log r) for n = label length; space O(1).
 */
public fun needsComposer(label: String): Boolean =
    label.length > REVIEW_LABEL_UNITS || '\n' in label || hasMention(label) || hasImageToken(label) || startsCommand(
        label,
    )

private fun startsCommand(label: String): Boolean = label.getOrNull(label.skipJsSpace()).let { it == '/' || it == '!' }

private fun hasImageToken(label: String): Boolean {
    var from = label.indexOf(IMAGE_TOKEN)
    var found = false
    while (!found && from >= 0) {
        found = label.getOrNull(from + IMAGE_TOKEN.length) in '0'..'9'
        from = label.indexOf(IMAGE_TOKEN, from + 1)
    }
    return found
}

private fun hasMention(label: String): Boolean {
    var at = label.indexOf('@')
    var found = false
    while (!found && at >= 0) {
        found = isMentionAt(label, at)
        at = label.indexOf('@', at + 1)
    }
    return found
}

private fun isMentionAt(label: String, at: Int): Boolean {
    val next = label.getOrNull(at + 1)
    val before = label.codePointBeforeUnit(at)
    return next != null && !next.isJsSpace() && (before == null || !isWordCharacter(before))
}

private fun isWordCharacter(codePoint: Int): Boolean =
    codePoint == '_'.code || codePoint == '.'.code || isLetterOrNumber(codePoint)
