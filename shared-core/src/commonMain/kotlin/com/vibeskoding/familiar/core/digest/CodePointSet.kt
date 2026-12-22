package com.vibeskoding.familiar.core.digest

private const val HEX_RADIX = 16
private const val PAIR_SIZE = 2

/**
 * An immutable set of code points held as ascending, non-overlapping ranges. [contains] is a binary search: O(log r)
 * for r ranges, no allocation. Built once from a table of `first-last` hexadecimal pairs ([UnicodeTables]).
 */
internal class CodePointSet private constructor(private val bounds: IntArray) {
    private val rangeCount: Int get() = bounds.size / PAIR_SIZE

    operator fun contains(codePoint: Int): Boolean {
        var low = 0
        var high = rangeCount - 1
        var found = false
        while (!found && low <= high) {
            val middle = (low + high) ushr 1
            when {
                codePoint < bounds[middle * PAIR_SIZE] -> high = middle - 1
                codePoint > bounds[middle * PAIR_SIZE + 1] -> low = middle + 1
                else -> found = true
            }
        }
        return found
    }

    companion object {
        /** The set of a table: lines of space separated `first-last` pairs in hexadecimal, ascending. */
        fun of(spec: List<String>): CodePointSet {
            val pairs = spec.flatMap { it.split(' ') }.filter { it.isNotEmpty() }
            val bounds = IntArray(pairs.size * PAIR_SIZE)
            pairs.forEachIndexed { index, pair ->
                val (first, last) = pair.split('-')
                bounds[index * PAIR_SIZE] = first.toInt(HEX_RADIX)
                bounds[index * PAIR_SIZE + 1] = last.toInt(HEX_RADIX)
            }
            return CodePointSet(bounds)
        }
    }
}
