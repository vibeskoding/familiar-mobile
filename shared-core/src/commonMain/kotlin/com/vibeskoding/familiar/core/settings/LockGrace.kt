package com.vibeskoding.familiar.core.settings

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/** How long the app may be in the background before it asks for the fingerprint again (US-071, US-078.1). */
public enum class LockGrace(override val key: String, public val time: Duration) : StoredChoice {
    OneMinute("1", 1.minutes),

    /** The default (US-071.1). */
    FiveMinutes("5", 5.minutes),
    FifteenMinutes("15", 15.minutes),
    ;

    public companion object {
        /** The choice stored as [key], or [FiveMinutes]. */
        public fun of(key: String): LockGrace = entries.stored(key, FiveMinutes)
    }
}
