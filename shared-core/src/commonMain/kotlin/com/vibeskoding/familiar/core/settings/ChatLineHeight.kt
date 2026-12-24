package com.vibeskoding.familiar.core.settings

/**
 * The line height of the text of the chat, as a factor of the letter size (US-227). The stored text is one of [keys];
 * the empty text, which a fresh install has, follows the density.
 */
public object ChatLineHeight {
    private const val SMALLEST_TENTHS = 12
    private const val LARGEST_TENTHS = 18
    private const val TENTHS = 10

    /** Where the choice stands while it follows the density, which gives this in both densities. */
    public const val FOLLOWED: Float = 1.5f

    /** Every value a person can choose, from 1.2 to 1.8 in steps of 0.1. */
    public val keys: List<String> = (SMALLEST_TENTHS..LARGEST_TENTHS).map { "${it / TENTHS}.${it % TENTHS}" }

    /** The chosen factor, or null when the line height follows the density, also for a damaged or unknown text. */
    public fun of(key: String): Float? = if (key in keys) key.toFloat() else null
}
