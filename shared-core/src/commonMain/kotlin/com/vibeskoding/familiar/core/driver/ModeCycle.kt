package com.vibeskoding.familiar.core.driver

/**
 * The order in which one version of the computer's program steps through every mode it knows, as recorded for that
 * version. A session that lacks a mode skips it. The program has one key for this, so a switch passes every mode
 * between the two.
 */
public data class ModeCycle(val order: List<SessionMode>) {
    init {
        require(order.size == SessionMode.entries.size && order.toSet().size == order.size) {
            "a cycle names every mode once"
        }
    }

    /**
     * The modes a switch from [current] to [target] passes in a session with the modes [offered]. A target the session
     * lacks is never reached, so all its other modes are passed.
     */
    internal fun between(current: SessionMode, target: SessionMode, offered: Set<SessionMode>): List<SessionMode> {
        val start = order.indexOf(current)
        val steps = (1 until order.size).map { order[(start + it) % order.size] }
        return steps.filter { it in offered }.takeWhile { it != target }
    }
}

/**
 * The loosest mode a switch from [current] to [target] can pass that lets more run than both of them, or null when it
 * passes none. The session is in that mode for a moment, so the person must agree to it by name.
 *
 * It fails closed. With [offered] null (a session does not say whether it has [SessionMode.Bypass]) every mode counts
 * as offered, and with [cycle] null (a program version whose order was not recorded) every offered mode counts as
 * passed. O(modes).
 */
public fun loosestModeOnTheWay(
    current: SessionMode,
    target: SessionMode,
    cycle: ModeCycle?,
    offered: Set<SessionMode>?,
): SessionMode? {
    if (current == target) return null
    val possible = offered ?: SessionMode.entries.toSet()
    val passed = cycle?.between(current, target, possible) ?: possible
    val limit = maxOf(current.looseness, target.looseness)
    return passed.filter { it.looseness > limit }.maxByOrNull { it.looseness }
}
