package com.vibeskoding.familiar.host.transport

import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

/** Every time budget of a connection, in one place (architecture section 6.1). */
public object HostTimings {
    /** The TCP handshake. */
    public val tcpConnect: Duration = 10.seconds

    /** From the first packet to the finished sign-in. */
    public val signIn: Duration = 25.seconds

    /** One answer of the SSH server, such as the end of a channel. */
    public val answer: Duration = 10.seconds

    /** Between two keep-alives; the link counts as dead after [MAX_MISSED_KEEP_ALIVES] without an answer (NFR-A3). */
    public val keepAlive: Duration = 15.seconds
    public const val MAX_MISSED_KEEP_ALIVES: Int = 3

    /** The computer ends a late script itself; the phone waits this much longer before it gives up. */
    public val scriptGrace: Duration = 5.seconds

    /** After a change of network, how long an open connection has to prove that it still works (NFR-A2). */
    public val probe: Duration = 2.seconds

    /**
     * A followed script ends itself after this time, so that nothing stays on a computer for ever even if the end of
     * its channel went unnoticed there. The reader follows again from its offset.
     */
    public val longestFollow: Duration = 24.hours

    /** Pause between two reads of the session list while the list is on screen. */
    public val refresh: Duration = 5.seconds

    /** Pause after a list the computer could not give; a missing command does not appear within seconds. */
    public val refreshAfterProblem: Duration = 15.seconds

    private val firstRetry: Duration = 1.seconds
    private val lastRetry: Duration = 60.seconds
    private const val DOUBLINGS_TO_LAST = 6

    /**
     * How long to wait after the [failures]th failure in a row: at least one second, at most twice as long as after the
     * failure before and never over a minute, drawn from [random] so that phones do not retry in step. O(1).
     */
    public fun retryPause(failures: Int, random: Random): Duration {
        val doublings = (failures - 1).coerceIn(0, DOUBLINGS_TO_LAST)
        val longest = minOf(firstRetry * (1 shl doublings), lastRetry)
        return firstRetry + (longest - firstRetry) * random.nextDouble()
    }
}
