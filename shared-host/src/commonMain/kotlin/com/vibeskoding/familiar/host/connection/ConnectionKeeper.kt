package com.vibeskoding.familiar.host.connection

import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.settings.BackgroundConnection
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.transformLatest

/** What the background rule watches. */
public class KeeperInputs(
    /** Whether a screen of the app is visible. */
    public val onScreen: Flow<Boolean>,
    public val policy: Flow<BackgroundConnection>,
    public val sessions: Flow<List<SessionEntry>>,
)

/**
 * Lets the connections of [pool] go that nobody needs while the app is in the background, and brings them back with
 * the screen (US-057, TE-95). [now] counts milliseconds, also while the phone sleeps, and never jumps.
 */
public class ConnectionKeeper(
    private val pool: ConnectionPool,
    private val inputs: KeeperInputs,
    private val now: () -> Long,
) {
    private val mutableKept = MutableStateFlow<KeptConnections>(KeptConnections.All)

    /** The person ended the background connection; it holds until the app is on screen again. */
    private val ended = MutableStateFlow(false)

    /** [resume] was asked for and not every computer has been called yet. */
    private val resuming = MutableStateFlow(false)

    /** What stays open now; whoever keeps the process alive follows it. */
    public val kept: StateFlow<KeptConnections> = mutableKept

    /** Applies the rule until it is cancelled. */
    public suspend fun run() {
        val called = mutableSetOf<Long>()
        decisions().collect { decision ->
            mutableKept.value = decision
            when (decision) {
                KeptConnections.All -> {
                    ended.value = false
                    resuming.value = false
                    pool.wake()
                }

                is KeptConnections.Only -> {
                    pool.keepOnly(decision.computers.keys)
                    if (resuming.value) call(decision.computers.keys, called)
                }
            }
        }
    }

    /** Dials those of [computers] that a resume has not dialled yet. */
    private suspend fun call(computers: Set<Long>, called: MutableSet<Long>) {
        for (computer in computers - called) {
            called += computer
            pool.retry(computer)
        }
    }

    /**
     * Brings every saved computer back although no screen is up, after an update of the app replaced the process
     * (TE-78). The rule then applies as usual: a computer without a working session goes after 10 minutes.
     */
    public fun resume() {
        resuming.value = true
    }

    /** Lets every background connection go at once, whatever the setting says. On screen there is none to end. */
    public fun endBackground() {
        if (mutableKept.value is KeptConnections.Only) ended.value = true
    }

    @OptIn(ExperimentalCoroutinesApi::class) // reason: transformLatest is the operator for a rule that also ages
    private fun decisions(): Flow<KeptConnections> = flow {
        var holds = emptyMap<Long, Hold>()
        // Starts without sessions: a list that never arrives must not keep every connection open.
        val active = inputs.sessions.map(::activeByComputer).onStart { emit(emptyMap()) }.distinctUntilChanged()
        val orders = combine(ended, resuming, ::Orders)
        combine(inputs.onScreen, inputs.policy, pool.states(), active, orders, ::BackgroundSituation)
            .map { situation ->
                if (situation.isResumed) resuming.value = false
                holds = holdsAfter(holds, situation, now())
                situation to holds
            }
            .transformLatest { (situation, current) ->
                do {
                    val nowMs = now()
                    emit(keptAt(situation, current, nowMs))
                    val next = current.values.mapNotNull { it.untilMs }.filter { it > nowMs }.minOrNull()
                    next?.let { delay(it - nowMs) }
                } while (next != null)
            }
            .distinctUntilChanged()
            .collect(::emit)
    }
}
