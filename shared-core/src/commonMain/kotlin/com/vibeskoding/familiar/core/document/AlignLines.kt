package com.vibeskoding.familiar.core.document

/** Deeper than this the rest stays unmatched, so that a hostile text cannot cost quadratic time. */
private const val MAX_DEPTH = 32

/** The lines [oldStart] until [oldEnd] of the old text against [newStart] until [newEnd] of the new one. */
private class Region(val oldStart: Int, val oldEnd: Int, val newStart: Int, val newEnd: Int, val depth: Int)

/**
 * For each line of [new] the line of [old] it was, or -1 for a line that is new (algorithm: patience diff). The
 * matches only go forward in both texts. O(d * n log n) time for n lines and a depth d of at most [MAX_DEPTH], O(n)
 * space.
 */
public fun alignLines(old: List<String>, new: List<String>): IntArray = LineAligner(old, new).align()

private class LineAligner(private val old: List<String>, private val new: List<String>) {
    private val matches = IntArray(new.size) { -1 }
    private val open = ArrayDeque<Region>()

    fun align(): IntArray {
        open += Region(0, old.size, 0, new.size, depth = 0)
        while (open.isNotEmpty()) {
            val middle = trimmed(open.removeLast())
            if (middle.depth < MAX_DEPTH) split(middle)
        }
        return matches
    }

    /** Matches the equal lines at both ends of [region] and returns what is between them. */
    private fun trimmed(region: Region): Region {
        val shorter = minOf(region.oldEnd - region.oldStart, region.newEnd - region.newStart)
        var top = 0
        while (top < shorter && old[region.oldStart + top] == new[region.newStart + top]) {
            matches[region.newStart + top] = region.oldStart + top
            top++
        }
        var bottom = 0
        while (bottom < shorter - top && old[region.oldEnd - 1 - bottom] == new[region.newEnd - 1 - bottom]) {
            bottom++
            matches[region.newEnd - bottom] = region.oldEnd - bottom
        }
        return Region(
            region.oldStart + top,
            region.oldEnd - bottom,
            region.newStart + top,
            region.newEnd - bottom,
            region.depth,
        )
    }

    /** Lines that occur once on both sides anchor the region; what is between two anchors is a region of its own. */
    private fun split(region: Region) {
        var oldFrom = region.oldStart
        var newFrom = region.newStart
        val anchors = longestRise(sharedOnce(region))
        for ((oldLine, newLine) in anchors) {
            matches[newLine] = oldLine
            open += Region(oldFrom, oldLine, newFrom, newLine, region.depth + 1)
            oldFrom = oldLine + 1
            newFrom = newLine + 1
        }
        if (anchors.isNotEmpty()) open += Region(oldFrom, region.oldEnd, newFrom, region.newEnd, region.depth + 1)
    }

    /** The pairs of lines that occur exactly once in both parts of [region], in the order of the new text. */
    private fun sharedOnce(region: Region): List<Pair<Int, Int>> {
        val oldOnce = placesOfUnique(old, region.oldStart, region.oldEnd)
        return placesOfUnique(new, region.newStart, region.newEnd)
            .mapNotNull { (line, place) -> oldOnce[line]?.let { it to place } }
    }

    private fun placesOfUnique(lines: List<String>, from: Int, until: Int): Map<String, Int> {
        val places = LinkedHashMap<String, Int>()
        for (index in from until until) places[lines[index]] = if (lines[index] in places) -1 else index
        return places.filterValues { it >= 0 }
    }
}

/** The longest part of [pairs] whose old lines only rise; the new ones already do (algorithm: patience sorting). */
private fun longestRise(pairs: List<Pair<Int, Int>>): List<Pair<Int, Int>> {
    val before = IntArray(pairs.size) { -1 }
    val tops = ArrayList<Int>()
    pairs.forEachIndexed { index, (oldLine, _) ->
        val pile = -1 - tops.binarySearchBy(oldLine) { pairs[it].first }
        if (pile > 0) before[index] = tops[pile - 1]
        if (pile == tops.size) tops += index else tops[pile] = index
    }
    return generateSequence(tops.lastOrNull()) { index -> before[index].takeIf { it >= 0 } }
        .map(pairs::get)
        .toList()
        .asReversed()
}
