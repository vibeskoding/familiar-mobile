package com.vibeskoding.familiar.core.settings

/** How much room the app leaves between and inside its rows (owner, 2026-12-25). */
public enum class DensityChoice(override val key: String) : StoredChoice {
    /** The default. */
    Normal("normal"),
    Compact("compact"),
    ;

    public companion object {
        /** The choice stored as [key], or [Normal]. */
        public fun of(key: String): DensityChoice = entries.stored(key, Normal)
    }
}
