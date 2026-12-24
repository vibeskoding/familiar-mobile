package com.vibeskoding.familiar.host.connection

import com.vibeskoding.familiar.core.connection.BackgroundStop
import com.vibeskoding.familiar.core.connection.StopReason
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.data.PhoneState
import com.vibeskoding.familiar.host.time.WallClock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** How and when a process of the app ended. */
public data class ProcessEnd(public val atMillis: Long, public val reason: StopReason)

/** What the phone remembers about processes of this app that have ended. */
public fun interface ProcessEnds {
    /** The first end at or after [sinceMillis] (epoch), or null when the phone does not know. */
    public suspend fun firstSince(sinceMillis: Long): ProcessEnd?
}

private const val NAMESPACE = "computers"
private const val SINCE = "background.since"
private const val UNSEEN = "background.unseen"
private const val STOP_PREFIX = "background.stop."
private const val FIELD_SEPARATOR = "|"
private const val FIELDS = 3

/** Technical safeguard: the log grows by itself for years, and older entries help nobody. */
internal const val KEPT_STOPS = 50

/**
 * Remembers when the background connection was ended for the app, so that the person learns that notifications may be
 * missing (US-057.5). A mark on the phone says that it runs; a mark found by a new process means it never ended well.
 */
public class BackgroundHealth(
    private val store: PhoneState,
    private val ends: ProcessEnds,
    private val clock: WallClock,
) {
    /** Every recorded stop, the newest first. */
    public val stops: Flow<List<BackgroundStop>> = store.entries(NAMESPACE).map { stopsOf(it.getOrNull().orEmpty()) }

    /** The newest stop the person has not put away yet. */
    public val unseen: Flow<BackgroundStop?> = store.entries(NAMESPACE).map { read ->
        val values = read.getOrNull().orEmpty()
        values[UNSEEN]?.let { key -> values[key]?.let { stopOf(key, it) } }
    }

    /** The person has read the notice. The log keeps the stop. */
    public suspend fun putAway() {
        store.write(NAMESPACE, mapOf(UNSEEN to null))
    }

    /** Settles what the last process left, then follows [service] until it is cancelled. */
    public suspend fun run(service: Flow<KeepAliveState>) {
        var since = values()[SINCE]?.toLongOrNull()
        if (since != null) {
            val end = ends.firstSince(since)
            record(BackgroundStop(since, end?.atMillis, end?.reason ?: StopReason.Unknown, clock.nowMillis()))
            since = null
        }
        service.collect { state ->
            when (state) {
                is KeepAliveState.Up -> if (since == null) since = clock.nowMillis().also { mark(it) }

                KeepAliveState.GivenUp -> {
                    val now = clock.nowMillis()
                    record(BackgroundStop(since ?: now, now, StopReason.System, now))
                    since = null
                }

                KeepAliveState.Off, KeepAliveState.Stopping -> if (since != null) {
                    since = null
                    mark(null)
                }

                is KeepAliveState.Starting -> Unit
            }
        }
    }

    private suspend fun mark(sinceMillis: Long?) {
        store.write(NAMESPACE, mapOf(SINCE to sinceMillis?.toString()))
    }

    private suspend fun record(stop: BackgroundStop) {
        val key = STOP_PREFIX + stop.startedAtMillis
        val text = listOf(stop.endedAtMillis ?: "", stop.noticedAtMillis, stop.reason.key).joinToString(FIELD_SEPARATOR)
        val tooOld = stopsOf(values()).drop(KEPT_STOPS - 1).associate { STOP_PREFIX + it.startedAtMillis to null }
        store.write(NAMESPACE, tooOld + mapOf(key to text, UNSEEN to key, SINCE to null))
    }

    private suspend fun values(): Map<String, String> = store.entries(NAMESPACE).first().getOrNull().orEmpty()
}

private fun stopsOf(values: Map<String, String>): List<BackgroundStop> =
    values.mapNotNull { (key, text) -> stopOf(key, text) }.sortedByDescending { it.startedAtMillis }

/** The stop stored as [text] under [key], or null when it is something else or damaged. */
private fun stopOf(key: String, text: String): BackgroundStop? {
    val started = key.takeIf { it.startsWith(STOP_PREFIX) }?.removePrefix(STOP_PREFIX)?.toLongOrNull()
    val fields = text.split(FIELD_SEPARATOR)
    val noticed = fields.getOrNull(1)?.toLongOrNull()
    if (started == null || noticed == null || fields.size != FIELDS) return null
    return BackgroundStop(started, fields.first().toLongOrNull(), StopReason.of(fields.last()), noticed)
}
