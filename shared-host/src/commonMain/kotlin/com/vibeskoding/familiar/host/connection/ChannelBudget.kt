package com.vibeskoding.familiar.host.connection

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** What a channel is for; the first one gets the next free place (architecture section 6.1). */
public enum class ChannelUse(internal val evictable: Boolean) {
    /** A pseudo-terminal. Nothing ever takes its place. */
    Terminal(evictable = false),

    /** The feed of approval events. A lost event is found again only after a reconnect, so it keeps its place. */
    Events(evictable = false),

    /** A script that ends by itself. */
    Script(evictable = false),

    /** The one SFTP channel. */
    Files(evictable = false),

    /** A followed file. Its reader starts again from the stored offset, so it can give up its place. */
    Tail(evictable = true),
}

/** One used place. [evicted] completes when a more important channel took it; the holder then closes its channel. */
public class ChannelLease(public val use: ChannelUse) {
    public val evicted: CompletableDeferred<Unit> = CompletableDeferred()
}

/**
 * Shares the [places] channels of one connection (TE-14). sshd ends a request over its `MaxSessions` (10 by default)
 * with an error, so the app stays below it and a new channel takes the place of the oldest [ChannelUse.Tail] instead.
 *
 * Scripts end by themselves, so they never push a tail out as long as another script runs: a burst waits in line. The
 * place of an evicted tail is given on at once; its channel closes a moment later, which the distance between 8
 * and 10 covers. O(p + w) per call, p = [places], w = waiting requests.
 */
public class ChannelBudget(private val places: Int = CHANNEL_LIMIT) {
    private class Waiting(val use: ChannelUse, val granted: CompletableDeferred<ChannelLease>)

    private val lock = Mutex()
    private val held = ArrayDeque<ChannelLease>()
    private val waiting = mutableListOf<Waiting>()

    /** Runs [block] with a place of its own and gives the place back on every way out. */
    public suspend fun <T> use(use: ChannelUse, block: suspend (ChannelLease) -> T): T {
        val lease = acquire(use)
        try {
            return block(lease)
        } finally {
            release(lease)
        }
    }

    /** A place for [use]; waits in line when none is free and none can be taken. The caller calls [release]. */
    public suspend fun acquire(use: ChannelUse): ChannelLease {
        val request = Waiting(use, CompletableDeferred())
        lock.withLock {
            waiting += request
            grant()
        }
        var kept = false
        try {
            return request.granted.await().also { kept = true }
        } finally {
            if (!kept) withContext(NonCancellable) { abandon(request) }
        }
    }

    /** Gives the place back; safe to call twice and after an eviction. */
    public suspend fun release(lease: ChannelLease): Unit = withContext(NonCancellable) {
        lock.withLock {
            held.remove(lease)
            grant()
        }
    }

    /** The caller was cancelled while it waited, perhaps in the moment after its place was granted. */
    private suspend fun abandon(request: Waiting) = lock.withLock {
        waiting.remove(request)
        if (request.granted.isCompleted) held.remove(request.granted.await())
        grant()
    }

    /** Serves the line, most important use first and oldest first within a use, until the next one has to wait. */
    private fun grant() {
        while (true) {
            val next = waiting.minByOrNull { it.use.ordinal } ?: return
            if (held.size >= places && !evictFor(next.use)) return
            waiting.remove(next)
            val lease = ChannelLease(next.use)
            held.addLast(lease)
            next.granted.complete(lease)
        }
    }

    private fun evictFor(use: ChannelUse): Boolean {
        val waitsForAnother = use == ChannelUse.Script && held.any { it.use == ChannelUse.Script }
        val oldest = held.firstOrNull { it.use.evictable }?.takeUnless { waitsForAnother }
        held.remove(oldest)
        oldest?.evicted?.complete(Unit)
        return oldest != null
    }

    public companion object {
        /** Two below the `MaxSessions` default of sshd (F13), so a session the person opens by hand still fits. */
        public const val CHANNEL_LIMIT: Int = 8
    }
}
