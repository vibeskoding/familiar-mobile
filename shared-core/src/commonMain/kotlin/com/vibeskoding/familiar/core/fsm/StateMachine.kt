package com.vibeskoding.familiar.core.fsm

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Marker for the root of a finite state machine's state hierarchy.
 *
 * Every direct implementer must be a `sealed` type so that a `when` over the state is exhaustive without `else`;
 * the architecture test enforces this.
 */
public interface FsmState

/** Pure transition function: the next state for a state and an event. It must not block or have side effects. */
public fun interface Transition<S : FsmState, in E : Any> {
    public fun next(state: S, event: E): S
}

/**
 * Explicit finite state machine (pattern: FSM with sealed states).
 *
 * [dispatch] is lock-free and safe to call from any thread; it retries the pure [Transition] when another thread
 * changed the state in between, so it is O(1) per attempt and the state is never torn.
 */
public class StateMachine<S : FsmState, in E : Any>(initial: S, private val transition: Transition<S, E>) {
    private val mutableState = MutableStateFlow(initial)

    /** The current state; cold-start safe and conflated like any `StateFlow`. */
    public val state: StateFlow<S> = mutableState.asStateFlow()

    /** Applies [event] and returns the state that this call produced. */
    public fun dispatch(event: E): S {
        while (true) {
            val current = mutableState.value
            val next = transition.next(current, event)
            if (mutableState.compareAndSet(current, next)) return next
        }
    }
}
