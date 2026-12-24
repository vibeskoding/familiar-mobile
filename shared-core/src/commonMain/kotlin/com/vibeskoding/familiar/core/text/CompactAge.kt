package com.vibeskoding.familiar.core.text

private const val MILLIS_PER_MINUTE = 60_000L
private const val MINUTES_PER_HOUR = 60L
private const val HOURS_PER_DAY = 24L

/** The unit an age is shown in. */
public enum class AgeUnit { Now, Minutes, Hours, Days }

/** An age in one unit, rounded down: 119 minutes is one hour. [amount] is 0 for [AgeUnit.Now]. */
public data class CompactAge(val amount: Long, val unit: AgeUnit)

/**
 * How long ago [thenMillis] was at [nowMillis] (both milliseconds since the epoch). Under a minute, or in the future
 * because the clocks of the phone and the computer differ, is [AgeUnit.Now]. O(1).
 */
public fun compactAge(thenMillis: Long, nowMillis: Long): CompactAge {
    val minutes = if (thenMillis >= nowMillis) 0L else (nowMillis - thenMillis) / MILLIS_PER_MINUTE
    val hours = minutes / MINUTES_PER_HOUR
    return when {
        minutes == 0L -> CompactAge(0L, AgeUnit.Now)
        hours == 0L -> CompactAge(minutes, AgeUnit.Minutes)
        hours < HOURS_PER_DAY -> CompactAge(hours, AgeUnit.Hours)
        else -> CompactAge(hours / HOURS_PER_DAY, AgeUnit.Days)
    }
}
