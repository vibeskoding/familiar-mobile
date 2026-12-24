package com.vibeskoding.familiar.core.approval

/** What a part of a line of a plan looks like; its marks, such as `**`, stay part of it. */
public enum class PlanSpanKind { Bold, Code, Link }

/** The characters [start] until [end] of a text. */
public data class PlanSpan(val start: Int, val end: Int, val kind: PlanSpanKind)

private const val BOLD = "**"

/** A web address ends before a space, a quote, a bracket of HTML or a backtick. */
private val ADDRESS = Regex("""https?://[^\s<>"'`]+""")
private const val END_MARKS = ".,;:!?*_~]|}"

/**
 * The parts of [text], a visible text of a plan, that look different, sorted by their start. A web address counts only
 * when it holds no backslash: what is shown as a `\u` code is not the address itself, so it is never offered to copy.
 * Time O(n log n) for n characters, space O(n).
 */
public fun planSpans(text: String): List<PlanSpan> {
    val spans = mutableListOf<PlanSpan>()
    var start = 0
    while (start <= text.length) {
        val end = text.indexOf('\n', start).takeIf { it >= 0 } ?: text.length
        marked(text, start, end, spans)
        start = end + 1
    }
    ADDRESS.findAll(text).filterNot { '\\' in it.value }.forEach { match ->
        val first = match.range.first
        spans += PlanSpan(first, first + addressLength(match.value), PlanSpanKind.Link)
    }
    return spans.sortedBy { it.start }
}

/** The mark that begins at [at] as a span of itself: a run of backticks, or outside of code a `**`. */
private fun markAt(text: String, at: Int, until: Int, inCode: Boolean): PlanSpan? {
    var end = at
    while (end < until && text[end] == '`') end++
    val isBold = !inCode && at + BOLD.length <= until && text.startsWith(BOLD, at)
    return when {
        end > at -> PlanSpan(at, end, PlanSpanKind.Code)
        isBold -> PlanSpan(at, at + BOLD.length, PlanSpanKind.Bold)
        else -> null
    }
}

/** Pairs of the same mark on the line from [from] until [until]. O(until - from). */
private fun marked(text: String, from: Int, until: Int, out: MutableList<PlanSpan>) {
    val open = mutableMapOf<PlanSpanKind, Int>()
    var at = from
    while (at < until) {
        val mark = markAt(text, at, until, inCode = PlanSpanKind.Code in open)
        if (mark != null) {
            val start = open.remove(mark.kind)
            if (start == null) open[mark.kind] = mark.start else out += PlanSpan(start, mark.end, mark.kind)
        }
        at = mark?.end ?: (at + 1)
    }
}

/** [address] without the punctuation of the sentence around it, such as the ")" of a Markdown link. O(n). */
private fun addressLength(address: String): Int {
    var unopened = address.count { it == ')' } - address.count { it == '(' }
    var length = address.length
    while (length > 0) {
        val last = address[length - 1]
        if (last == ')' && unopened > 0) {
            unopened--
        } else if (last !in END_MARKS) {
            break
        }
        length--
    }
    return length
}
