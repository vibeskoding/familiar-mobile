package com.vibeskoding.familiar.core.compose

/** Stores a list of texts as one text: each is written as `length:text`, so any text is kept as it is. O(length). */
public object TextList {
    private const val MARK = ':'

    /** [texts] as one text; the empty list is the empty text. */
    public fun encode(texts: List<String>): String = buildString {
        texts.forEach { append(it.length).append(MARK).append(it) }
    }

    /** The texts [encode] wrote, or null when [stored] is something else. */
    public fun decode(stored: String): List<String>? {
        val texts = mutableListOf<String>()
        var at = 0
        while (at < stored.length) {
            val mark = stored.indexOf(MARK, at)
            val length = if (mark < 0) null else stored.substring(at, mark).toIntOrNull()
            if (length == null || length < 0 || length > stored.length - mark - 1) return null
            texts += stored.substring(mark + 1, mark + 1 + length)
            at = mark + 1 + length
        }
        return texts
    }
}
