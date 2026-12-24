package com.vibeskoding.familiar.core.approval

import com.vibeskoding.familiar.core.fsm.StateMachine
import kotlin.test.Test
import kotlin.test.assertEquals

class AppLockTest {
    private val lock = StateMachine<LockState, LockEvent>(LockState.Locked(), LockTransition)
    private val open = LockState.Open()

    private fun back(hiddenAt: Long, shownAt: Long): LockState {
        lock.dispatch(LockEvent.Confirmed)
        lock.dispatch(LockEvent.Hidden(hiddenAt))
        return lock.dispatch(LockEvent.Shown(shownAt))
    }

    @Test
    fun aNewStartIsLockedUntilThePersonIsConfirmed() {
        assertEquals(LockState.Locked(), lock.dispatch(LockEvent.Shown(0)))
        assertEquals(LockState.Locked(hiddenAtMillis = 1), lock.dispatch(LockEvent.Hidden(1)))
        assertEquals(LockState.Locked(), lock.dispatch(LockEvent.Shown(2)))
        assertEquals(open, lock.dispatch(LockEvent.Confirmed))
    }

    @Test
    fun fiveMinutesInTheBackgroundIsTheLimit() {
        assertEquals(open, back(hiddenAt = 1_000, shownAt = 1_000 + 299_000))
        assertEquals(open, back(hiddenAt = 1_000, shownAt = 1_000 + 300_000))
        assertEquals(LockState.Locked(), back(hiddenAt = 1_000, shownAt = 1_000 + 301_000))
    }

    @Test
    fun theFirstMomentInTheBackgroundCounts() {
        lock.dispatch(LockEvent.Confirmed)
        lock.dispatch(LockEvent.Hidden(1_000))
        lock.dispatch(LockEvent.Hidden(200_000))
        assertEquals(LockState.Locked(), lock.dispatch(LockEvent.Shown(302_000)))
    }

    /** The system's screen-lock page covers the app, so the confirmation can arrive while the app is hidden. */
    @Test
    fun aConfirmationWhileHiddenDoesNotForgetTheTimeInTheBackground() {
        val starts = listOf(LockState.Locked(), LockState.Open())
        starts.forEach { start ->
            fun shownAt(atMillis: Long): LockState {
                val machine = StateMachine<LockState, LockEvent>(start, LockTransition)
                machine.dispatch(LockEvent.Hidden(1_000))
                machine.dispatch(LockEvent.Confirmed)
                return machine.dispatch(LockEvent.Shown(atMillis))
            }
            assertEquals(open, shownAt(1_000 + 299_000), "$start")
            assertEquals(LockState.Locked(), shownAt(1_000 + 301_000), "$start")
        }
    }

    @Test
    fun lockingByHandHoldsUntilThePersonIsConfirmed() {
        lock.dispatch(LockEvent.Confirmed)
        val locked = LockState.Locked(asked = true)
        assertEquals(locked, lock.dispatch(LockEvent.LockNow))
        assertEquals(locked, lock.dispatch(LockEvent.Shown(1)))
        lock.dispatch(LockEvent.Hidden(2))
        assertEquals(locked, lock.dispatch(LockEvent.Shown(3)))
        assertEquals(open, lock.dispatch(LockEvent.Confirmed))
    }

    @Test
    fun lockingByHandInTheBackgroundDoesNotWaitForTheGrace() {
        lock.dispatch(LockEvent.Confirmed)
        lock.dispatch(LockEvent.Hidden(1_000))
        assertEquals(LockState.Locked(hiddenAtMillis = 1_000, asked = true), lock.dispatch(LockEvent.LockNow))
        assertEquals(LockState.Locked(asked = true), lock.dispatch(LockEvent.Shown(1_001)))
    }

    @Test
    fun aClockThatGoesBackLocks() {
        assertEquals(LockState.Locked(), back(hiddenAt = 1_000, shownAt = 999))
    }
}
