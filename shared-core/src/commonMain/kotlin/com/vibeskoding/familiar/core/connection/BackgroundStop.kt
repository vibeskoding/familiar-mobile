package com.vibeskoding.familiar.core.connection

/** Why the background connection ended although the app still wanted it. [key] is the stored value. */
public enum class StopReason(public val key: String) {
    /** Android ended the app or its service: memory, battery or its own rules. */
    System("system"),

    /** The app was closed by force; some phones report their own battery saver like this too. */
    Closed("closed"),

    /** The app itself failed. */
    Fault("fault"),

    Updated("updated"),
    Restarted("restarted"),
    Unknown("unknown"),
    ;

    public companion object {
        /** The reason stored as [key]. */
        public fun of(key: String): StopReason = entries.firstOrNull { it.key == key } ?: Unknown
    }
}

/** One time the background connection was ended for the app. All times are epoch milliseconds. */
public data class BackgroundStop(
    public val startedAtMillis: Long,
    /** Null when the phone does not say it. */
    public val endedAtMillis: Long?,
    public val reason: StopReason,
    /** When the app ran again and saw it: between the end and this moment nothing could be reported. */
    public val noticedAtMillis: Long,
)
