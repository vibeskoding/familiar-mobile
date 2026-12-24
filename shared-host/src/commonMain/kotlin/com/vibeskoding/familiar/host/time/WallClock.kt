package com.vibeskoding.familiar.host.time

/** The current time as a dependency, so that tests decide it. */
public fun interface WallClock {
    /** Milliseconds since the epoch. */
    public fun nowMillis(): Long
}
