package com.vibeskoding.familiar.core.document

/** Unchanged lines shown around a change. */
private const val CONTEXT_LINES = 3

private class DiffLine(val mark: Char, val text: String, val oldBefore: Int, val newBefore: Int)

/**
 * The difference from [old] to [new] in the unified format, or an empty text when there is none. [oldTitle] and
 * [newTitle] name the two sides. The cost is that of [alignLines].
 */
public fun unifiedDiff(old: String, new: String, oldTitle: String, newTitle: String): String {
    val lines = diffLines(old.split('\n'), new.split('\n'))
    val changed = lines.indices.filter { lines[it].mark != ' ' }
    if (changed.isEmpty()) return ""
    return buildString {
        append("--- $oldTitle\n+++ $newTitle\n")
        hunksOf(changed, lines.lastIndex).forEach { appendHunk(lines.subList(it.first, it.last + 1)) }
    }
}

/** What was removed stands before what came in its place. */
private fun diffLines(old: List<String>, new: List<String>): List<DiffLine> = buildList {
    var next = 0
    val origins = alignLines(old, new)
    val keptFrom = nextKept(origins, old.size)
    new.forEachIndexed { index, line ->
        while (next < keptFrom[index]) add(DiffLine('-', old[next], next++, index))
        if (origins[index] >= 0) add(DiffLine(' ', line, next++, index)) else add(DiffLine('+', line, next, index))
    }
    while (next < old.size) add(DiffLine('-', old[next], next++, new.size))
}

/** For each new line the old line that is kept next, from this line on; [end] when there is none. */
private fun nextKept(origins: IntArray, end: Int): IntArray {
    val kept = IntArray(origins.size)
    var next = end
    for (index in origins.indices.reversed()) {
        if (origins[index] >= 0) next = origins[index]
        kept[index] = next
    }
    return kept
}

/** The changed lines with their context; two changes whose context touches share one hunk. */
private fun hunksOf(changed: List<Int>, last: Int): List<IntRange> = buildList {
    for (index in changed) {
        val from = maxOf(0, index - CONTEXT_LINES)
        val until = minOf(last, index + CONTEXT_LINES)
        val before = lastOrNull()
        if (before != null && from <= before.last + 1) set(lastIndex, before.first..until) else add(from..until)
    }
}

private fun StringBuilder.appendHunk(lines: List<DiffLine>) {
    val old = range(lines.first().oldBefore, lines.count { it.mark != '+' })
    val new = range(lines.first().newBefore, lines.count { it.mark != '-' })
    append("@@ -$old +$new @@\n")
    lines.forEach { append(it.mark).append(it.text).append('\n') }
}

/** Lines count from 1; an empty side names the line before it. */
private fun range(before: Int, count: Int): String = "${if (count == 0) before else before + 1},$count"
