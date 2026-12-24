package com.vibeskoding.familiar.core.settings

/**
 * The line height of the text of the chat, as a factor of the letter size (US-227). The stored text is one of [keys];
 * the empty text, which a fresh install has, follows the density.
 */
public object ChatLineHeight {
    /** Where the choice stands while it follows the density, which gives this in both densities. */
    public const val FOLLOWED: Float = 1.5f

    /** Every value a person can choose, from 1.2 to 1.8 in steps of 0.1. */
    public val keys: List<String> = LineHeightChoice.entries.map { it.key }

    /** The chosen factor, or null when the line height follows the density, also for a damaged or unknown text. */
    public fun of(key: String): Float? = if (key in keys) key.toFloat() else null
}

/** One line height the settings offer; [key] is the factor as the store keeps it. */
public enum class LineHeightChoice(override val key: String) : StoredChoice {
    Tight("1.2"),
    Snug("1.3"),
    Close("1.4"),
    Standard("1.5"),
    Relaxed("1.6"),
    Open("1.7"),
    Loose("1.8"),
    ;

    public companion object {
        /** The choice stored as [key]; the density's own height shows as [Standard], which is what it gives. */
        public fun of(key: String): LineHeightChoice = entries.stored(key, Standard)
    }
}
