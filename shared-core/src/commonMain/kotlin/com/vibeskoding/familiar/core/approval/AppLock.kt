package com.vibeskoding.familiar.core.approval

import com.vibeskoding.familiar.core.fsm.FsmState
import com.vibeskoding.familiar.core.fsm.Transition

/**
 * Whether the app shows its content (US-071). [hiddenAtMillis] is when the app went to the background, or null while it
 * is on the screen; both states keep it, because the person can be confirmed while the app is hidden, for example by
 * the system's own screen-lock page. A new process always starts [Locked].
 */
public sealed interface LockState : FsmState {
    public val hiddenAtMillis: Long?

    /** [asked] when the person locked the app by hand: then it stays locked also when the app lock is off. */
    public data class Locked(override val hiddenAtMillis: Long? = null, val asked: Boolean = false) : LockState

    public data class Open(override val hiddenAtMillis: Long? = null) : LockState
}

/** What happens to the lock. Times come from a clock that also runs while the phone sleeps and cannot be set. */
public sealed interface LockEvent {
    /** The system confirmed the person. */
    public data object Confirmed : LockEvent

    /** The person asked to lock now, for example from a notification. */
    public data object LockNow : LockEvent

    public data class Hidden(val atMillis: Long) : LockEvent

    public data class Shown(val atMillis: Long) : LockEvent
}

/** How long the app stays open in the background (DEC-24): five minutes. An answer to a card never uses it. */
public const val LOCK_GRACE_MILLIS: Long = 5L * 60L * 1_000L

/**
 * The rules of the app lock. A confirmation opens the lock but never forgets that the app is hidden, so the time in the
 * background always counts when it is shown again. O(1).
 */
public val LockTransition: Transition<LockState, LockEvent> = Transition { state, event ->
    when (event) {
        LockEvent.Confirmed -> LockState.Open(state.hiddenAtMillis)

        LockEvent.LockNow -> LockState.Locked(state.hiddenAtMillis, asked = true)

        is LockEvent.Hidden -> {
            val since = state.hiddenAtMillis ?: event.atMillis
            when (state) {
                is LockState.Locked -> state.copy(hiddenAtMillis = since)
                is LockState.Open -> LockState.Open(since)
            }
        }

        is LockEvent.Shown -> when (state) {
            is LockState.Locked -> state.copy(hiddenAtMillis = null)

            is LockState.Open ->
                if (isWithinGrace(state.hiddenAtMillis, event.atMillis)) LockState.Open() else LockState.Locked()
        }
    }
}

/** A clock that went back proves nothing about the time that passed, so it locks. */
private fun isWithinGrace(hiddenAtMillis: Long?, atMillis: Long): Boolean =
    hiddenAtMillis == null || atMillis - hiddenAtMillis in 0..LOCK_GRACE_MILLIS
