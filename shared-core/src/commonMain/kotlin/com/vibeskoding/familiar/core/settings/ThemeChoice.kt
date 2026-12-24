package com.vibeskoding.familiar.core.settings

/** Which theme the app uses (US-078.1). */
public enum class ThemeChoice(override val key: String) : StoredChoice {
    /** The theme of the phone: the default. */
    System("system"),
    Light("light"),
    Dark("dark"),
    ;

    public companion object {
        /** The choice stored as [key], or [System]. */
        public fun of(key: String): ThemeChoice = entries.stored(key, System)
    }
}
