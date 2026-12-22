package com.vibeskoding.familiar.core.cache

/** Why the clock shows nothing. [key] is the stable wire name the conformance corpus uses. */
public enum class HiddenReason(public val key: String) {
    /** The session is working: the host refreshes the cache at request start, but the transcript has no record yet. */
    Busy("busy"),

    /** The main transcript has no usable assistant record. */
    NoUsage("no_usage"),

    /** The latest assistant record read and wrote no cache tokens. */
    NoCacheTokens("no_cache_tokens"),

    /** The conversation was compacted after the latest assistant record, so the cache was rebuilt. */
    Compacted("compacted"),
}

/** The prompt-cache clock of one session. [key] of each state is the wire name the conformance corpus uses. */
public sealed interface CacheClock {
    public val key: String

    /** Nothing to show. */
    public data class Hidden(val reason: HiddenReason) : CacheClock {
        override val key: String get() = "hidden"
    }

    /** More than 20% of the lifetime is left; [minutesLeft] is rounded up. */
    public data class Warm(val ttl: CacheTtl, val minutesLeft: Int) : CacheClock {
        override val key: String get() = "warm"
    }

    /** 20% or less of the lifetime is left; [minutesLeft] is rounded up and at least 1. */
    public data class Cooling(val ttl: CacheTtl, val minutesLeft: Int) : CacheClock {
        override val key: String get() = "cooling"
    }

    /** The entry has expired. */
    public data class Cold(val ttl: CacheTtl) : CacheClock {
        override val key: String get() = "cold"
    }
}
