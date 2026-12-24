package com.vibeskoding.familiar.app.presentation.chat

/**
 * Where the messages of the person start among the rows of a conversation; one that a rewind took out is none.
 * [places] are the row numbers in rising order.
 */
internal class Prompts private constructor(private val places: IntArray) {
    val isEmpty: Boolean get() = places.isEmpty()

    /** The last message that starts at [row] or before it, or `null`. O(log n). */
    fun lastUpTo(row: Int): Int? = places.getOrNull(countUpTo(row) - 1)

    /** The first message that starts after [row], or `null`. O(log n). */
    fun firstAfter(row: Int): Int? = places.getOrNull(countUpTo(row))

    private fun countUpTo(row: Int): Int {
        val found = places.binarySearch(row)
        return if (found >= 0) found + 1 else -(found + 1)
    }

    companion object {
        /** O(n) for n rows. */
        fun of(rows: List<ChatRow>): Prompts {
            val places = mutableListOf<Int>()
            var isRewound = false
            rows.forEachIndexed { index, row ->
                when {
                    row is ChatRow.Rewound -> isRewound = row.expansion == Expansion.Open
                    row is ChatRow.Point && row.kind == PointKind.RewoundEnd -> isRewound = false
                    row is ChatRow.Message && row.isMessage && !isRewound -> places += index
                }
            }
            return Prompts(places.toIntArray())
        }
    }
}
