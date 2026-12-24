package com.vibeskoding.familiar.core.approval

import com.vibeskoding.familiar.core.fsm.FsmState
import com.vibeskoding.familiar.core.fsm.Transition

/** Whether the app shows its content (US-071). A new process always starts [Locked]. */
public sealed interface LockState : FsmState {
    public data object Locked : LockState

    /** Open. [hiddenAtMillis] is when the app went to the background, or null while it is on the screen. */
    public data class Open(val hiddenAtMillis: Long?) : LockState
}

/** What happens to the lock. Times come from a clock that also runs while the phone sleeps and cannot be set. */
public sealed interface LockEvent {
    /** The system confirmed the person. */
    public data object Confirmed : LockEvent

    public data class Hidden(val atMillis: Long) : LockEvent

    public data class Shown(val atMillis: Long) : LockEvent
}

/** How long the app stays open in the background (DEC-24): five minutes. An answer to a card never uses it. */
public const val LOCK_GRACE_MILLIS: Long = 5L * 60L * 1_000L

/** The rules of the app lock. O(1). */
public val LockTransition: Transition<LockState, LockEvent> = Transition { state, event ->
    when (event) {
        LockEvent.Confirmed -> LockState.Open(hiddenAtMillis = null)

        is LockEvent.Hidden -> when (state) {
            LockState.Locked -> state
            is LockState.Open -> LockState.Open(state.hiddenAtMillis ?: event.atMillis)
        }

        is LockEvent.Shown -> when (state) {
            LockState.Locked -> state
            is LockState.Open -> shownAgain(state.hiddenAtMillis, event.atMillis)
        }
    }
}

/** A clock that went back proves nothing about the time that passed, so it locks. */
private fun shownAgain(hiddenAtMillis: Long?, atMillis: Long): LockState =
    if (hiddenAtMillis == null || atMillis - hiddenAtMillis in 0..LOCK_GRACE_MILLIS) {
        LockState.Open(hiddenAtMillis = null)
    } else {
        LockState.Locked
    }
