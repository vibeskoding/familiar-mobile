package com.vibeskoding.familiar.adapter.cli.hooks

/** [piece] after the last child of [parent], on a line like the one before it. */
internal fun appended(text: String, parent: JsonNode, piece: String): String {
    val last = parent.children.lastOrNull()
    val before = parent.children.getOrNull(parent.children.size - 2)?.until?.plus(1) ?: parent.inside
    val gap = last?.let { text.substring(before, it.from).takeIf(String::isBlank) }.orEmpty()
    val at = last?.until ?: parent.inside
    val comma = if (last == null) "" else ",$gap"
    return text.replaceRange(at, at, comma + piece)
}

/** [text] without the child [index] of [parent] and one comma: the one before it, or for the first child the next. */
internal fun without(text: String, parent: JsonNode, index: Int): String {
    val child = parent.children[index]
    val before = parent.children.getOrNull(index - 1)
    val after = parent.children.getOrNull(index + 1)
    return when {
        before != null -> text.removeRange(before.until, child.until)
        after != null -> text.removeRange(child.from, after.from)
        else -> text.removeRange(child.from, child.until)
    }
}
