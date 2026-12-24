package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.connection.HostLink
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private val FIRST_PAUSE = 250.milliseconds
private val LONGEST_PAUSE = 30.seconds

/** How following over one connection ended: [failure] is why, or `null`, and [brought] whether it gave something. */
internal data class FollowEnd(val failure: HostError?, val brought: Boolean)

/**
 * Runs [once] over one connection to [computerId] after the other until it is cancelled, and tells [onFailure] why one
 * ended (pattern: retry with exponential backoff). It goes on as soon as the computer is back, and with longer and
 * longer pauses while something else is wrong.
 */
internal suspend fun HostConnections.followAgain(
    computerId: Long,
    onFailure: suspend (HostError) -> Unit,
    once: suspend (HostLink) -> FollowEnd,
): Nothing {
    var pause = FIRST_PAUSE
    while (true) {
        val end = when (val link = link(computerId)) {
            is Outcome.Failure -> FollowEnd(link.error, brought = false)
            is Outcome.Success -> once(link.value)
        }
        end.failure?.let { onFailure(it) }
        pause = if (end.brought) FIRST_PAUSE else (pause * 2).coerceAtMost(LONGEST_PAUSE)
        delay(pause)
        // Asking for the link again would connect a computer that the person disconnected, so its state is awaited.
        if (end.failure == HostError.NotConnected) states().first { it[computerId] is ConnectionState.Online }
    }
}
