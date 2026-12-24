package com.vibeskoding.familiar.core.approval

/**
 * Lets one gesture answer one card (DEC-194). A press on an answer is dropped when it begins less than [SETTLE_MS]
 * after a card arrived, moved or left or the screen opened, because the person then aimed at something else, and when
 * it is the second tap of a double tap. A dropped press starts the wait again, so fast tapping never gets through.
 *
 * It belongs to one screen and one thread. Times are milliseconds of a clock that never goes back. O(1).
 */
public class TapGuard(openedAtMillis: Long) {
    private var unsettledAt = openedAtMillis
    private var lastPressAt: Long? = null

    /** A card arrived, moved, changed its size or left. */
    public fun cardsMoved(atMillis: Long) {
        unsettledAt = maxOf(unsettledAt, atMillis)
    }

    /** Whether the press that began at [atMillis] may answer. */
    public fun accepts(atMillis: Long): Boolean {
        val doubled = lastPressAt?.let { atMillis - it < DOUBLE_TAP_MS } ?: false
        val accepted = atMillis - unsettledAt >= SETTLE_MS && !doubled
        lastPressAt = atMillis
        if (!accepted) unsettledAt = maxOf(unsettledAt, atMillis)
        return accepted
    }

    public companion object {
        /** How long the cards must have stood still. */
        public const val SETTLE_MS: Long = 500

        /** The platform's longest time between the two taps of a double tap. */
        public const val DOUBLE_TAP_MS: Long = 300
    }
}
