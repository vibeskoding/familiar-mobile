package com.vibeskoding.familiar.app.presentation.composer

import androidx.compose.foundation.text.input.TextFieldState
import com.vibeskoding.familiar.core.compose.mentionOf

/** Writes the mention of [path] into the box with a space behind it, and one before it when a word stands there. */
internal fun TextFieldState.insertMention(place: MentionPlace, path: String, root: String?): Unit = edit {
    val typed = place.typedAt?.takeIf { it < length && charAt(it) == MENTION_MARK }
    val from = typed ?: selection.min
    val to = if (typed == null) selection.max else typed + 1
    val before = if (from > 0 && !charAt(from - 1).isWhitespace()) " " else ""
    val text = before + mentionOf(path, root) + " "
    replace(from, to, text)
    placeCursorBeforeCharAt(from + text.length)
}

/** Opens the picker: typed at the start or after white space. In an address such as `a@b` it does not. */
internal const val MENTION_MARK = '@'
