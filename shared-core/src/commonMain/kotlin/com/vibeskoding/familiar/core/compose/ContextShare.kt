package com.vibeskoding.familiar.core.compose

import com.vibeskoding.familiar.core.session.ContextUse

private const val FULL = 100
private const val FILLING_FROM = 80
private const val ALMOST_FULL_FROM = 95
private const val THINNEST_WEDGE = 4
private const val WIDEST_WEDGE = 96

/** How urgent the room left in the context is (US-197.1). */
public enum class ContextLevel { Normal, Filling, AlmostFull }

/** The share of the context a session uses, [percent] in whole percent from 0 to 100. */
public data class ContextShare(val percent: Int) {
    public val level: ContextLevel
        get() = when {
            percent >= ALMOST_FULL_FROM -> ContextLevel.AlmostFull
            percent >= FILLING_FROM -> ContextLevel.Filling
            else -> ContextLevel.Normal
        }

    /** What a pie draws: a little use and a little room stay visible, and only the real ends look empty or full. */
    public val drawnPercent: Int
        get() = if (percent == 0 || percent == FULL) percent else percent.coerceIn(THINNEST_WEDGE, WIDEST_WEDGE)

    public companion object {
        /** The share of [use] rounded down, or null when its numbers make no sense. */
        public fun of(use: ContextUse): ContextShare? = when {
            use.limitTokens <= 0 || use.usedTokens < 0 -> null
            use.usedTokens >= use.limitTokens -> ContextShare(FULL)
            else -> ContextShare((use.usedTokens * FULL.toDouble() / use.limitTokens).toInt())
        }
    }
}
