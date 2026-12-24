package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.text.trimJs

/** Blocks written for the model, cut out of a prompt. */
private val HIDDEN_TAGS = listOf("system-reminder", "local-command-caveat", "ide_opened_file", "ide_selection")

private val BLANK_RUN = Regex("\n{3,}")

private class Tag(name: String) {
    val opener = "<$name>"
    val closer = "</$name>"
}

private val TAGS = HIDDEN_TAGS.map(::Tag)

/** A text [kept] without its hidden blocks, and the [blocks] as they were cut out, in order. */
internal data class HiddenSplit(val kept: String, val blocks: List<String>)

/**
 * [text] without its complete hidden blocks and the blank run each leaves. A block ends at the first closer of its tag;
 * an opener without one stays. Time O(n): the closer of a tag that is never closed is looked for once, not once per
 * opener. A text with nothing to cut comes back as it is.
 */
internal fun splitHidden(text: String): HiddenSplit {
    val unclosed = mutableSetOf<Tag>()
    val blocks = mutableListOf<String>()
    val kept = StringBuilder()
    var copied = 0
    var at = text.indexOf('<')
    while (at >= 0) {
        var next = at + 1
        val tag = TAGS.firstOrNull { text.startsWith(it.opener, at) }?.takeUnless { it in unclosed }
        if (tag != null) {
            val end = text.indexOf(tag.closer, at + tag.opener.length)
            if (end < 0) {
                unclosed += tag
            } else {
                kept.append(text, copied, at)
                copied = end + tag.closer.length
                blocks += text.substring(at, copied)
                next = copied
            }
        }
        at = text.indexOf('<', next)
    }
    if (blocks.isEmpty()) return HiddenSplit(text, blocks)
    val rest = kept.append(text, copied, text.length).toString().replace(BLANK_RUN, "\n\n").trimJs()
    return HiddenSplit(rest, blocks)
}

internal fun stripHidden(text: String): String = splitHidden(text).kept
