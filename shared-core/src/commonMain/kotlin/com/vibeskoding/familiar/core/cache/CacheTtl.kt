package com.vibeskoding.familiar.core.cache

private const val FIVE_MINUTES_SECONDS = 300
private const val ONE_HOUR_SECONDS = 3600

/** How long the host keeps a prompt-cache entry after the request that wrote or last read it. */
public enum class CacheTtl(
    /** The wire name the transcript and the conformance corpus use. */
    public val key: String,
    /** Lifetime of the entry in seconds. */
    public val seconds: Int,
) {
    /** The default lifetime. */
    FiveMinutes("5m", FIVE_MINUTES_SECONDS),

    /** The extended lifetime. */
    OneHour("1h", ONE_HOUR_SECONDS),
}
