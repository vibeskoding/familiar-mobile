package com.vibeskoding.familiar.core.format

private const val MILLIS_PER_TENTH = 100L
private const val TENTHS_PER_SECOND = 10L
private const val MILLIS_PER_SECOND = 1_000L
private const val PRECISE_BELOW_MILLIS = 10_000L
private const val SECONDS_PER_MINUTE = 60L
private const val MINUTES_PER_HOUR = 60L
private const val HOURS_PER_DAY = 24L

/** How exactly an elapsed time is shown. */
public enum class ElapsedStyle {
    /** Whole seconds: "2m 0s". */
    Normal,

    /** One decimal below 10 seconds, for the time a tool took: "2.1s". */
    Precise,

    /** Without zero seconds: "2m". */
    Compact,
}

/**
 * An elapsed time, rounded down: "18s", "59m 59s", "3h 0m", "3d 4h". A missing or negative time reads as zero. The
 * unit letters are the same in every language of the app.
 */
public fun formatElapsed(millis: Long?, style: ElapsedStyle = ElapsedStyle.Normal): String {
    val time = (millis ?: 0L).coerceAtLeast(0L)
    if (style == ElapsedStyle.Precise && time < PRECISE_BELOW_MILLIS) {
        val tenths = time / MILLIS_PER_TENTH
        return "${tenths / TENTHS_PER_SECOND}.${tenths % TENTHS_PER_SECOND}s"
    }
    val seconds = time / MILLIS_PER_SECOND
    val minutes = seconds / SECONDS_PER_MINUTE
    val hours = minutes / MINUTES_PER_HOUR
    val secondsLeft = seconds % SECONDS_PER_MINUTE
    return when {
        minutes == 0L -> "${seconds}s"
        hours == 0L && style == ElapsedStyle.Compact && secondsLeft == 0L -> "${minutes}m"
        hours == 0L -> "${minutes}m ${secondsLeft}s"
        hours < HOURS_PER_DAY -> "${hours}h ${minutes % MINUTES_PER_HOUR}m"
        else -> "${hours / HOURS_PER_DAY}d ${hours % HOURS_PER_DAY}h"
    }
}
