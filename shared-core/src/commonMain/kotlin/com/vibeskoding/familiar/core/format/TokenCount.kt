package com.vibeskoding.familiar.core.format

private const val THOUSAND = 1_000L
private const val TENTHS_PER_THOUSAND = 10_000L

/**
 * A number of tokens as every screen shows it: whole below 1,000, then one decimal in thousands ("1.0k") and in
 * millions ("1.0M"), rounded half up. Nothing is ever shown as "1000.0k"; a missing or negative count reads "0".
 */
public fun formatTokens(count: Long?): String {
    val tokens = (count ?: 0L).coerceAtLeast(0L)
    return when {
        tokens < THOUSAND -> tokens.toString()
        roundedTenths(tokens, THOUSAND) < TENTHS_PER_THOUSAND -> "${withTenth(tokens, THOUSAND)}k"
        else -> "${withTenth(tokens, THOUSAND * THOUSAND)}M"
    }
}
