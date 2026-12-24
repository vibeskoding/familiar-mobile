package com.vibeskoding.familiar.core.approval

import com.vibeskoding.familiar.core.fsm.StateMachine
import kotlin.test.Test
import kotlin.test.assertEquals

class AppLockTest {
    private val lock = StateMachine(LockState.Locked, LockTransition)
    private val open = LockState.Open(hiddenAtMillis = null)

    private fun back(hiddenAt: Long, shownAt: Long): LockState {
        lock.dispatch(LockEvent.Confirmed)
        lock.dispatch(LockEvent.Hidden(hiddenAt))
        return lock.dispatch(LockEvent.Shown(shownAt))
    }

    @Test
    fun aNewStartIsLockedUntilThePersonIsConfirmed() {
        assertEquals(LockState.Locked, lock.dispatch(LockEvent.Shown(0)))
        assertEquals(LockState.Locked, lock.dispatch(LockEvent.Hidden(1)))
        assertEquals(LockState.Locked, lock.dispatch(LockEvent.Shown(2)))
        assertEquals(open, lock.dispatch(LockEvent.Confirmed))
    }

    @Test
    fun fiveMinutesInTheBackgroundIsTheLimit() {
        assertEquals(open, back(hiddenAt = 1_000, shownAt = 1_000 + 299_000))
        assertEquals(open, back(hiddenAt = 1_000, shownAt = 1_000 + 300_000))
        assertEquals(LockState.Locked, back(hiddenAt = 1_000, shownAt = 1_000 + 301_000))
    }

    @Test
    fun theFirstMomentInTheBackgroundCounts() {
        lock.dispatch(LockEvent.Confirmed)
        lock.dispatch(LockEvent.Hidden(1_000))
        lock.dispatch(LockEvent.Hidden(200_000))
        assertEquals(LockState.Locked, lock.dispatch(LockEvent.Shown(302_000)))
    }

    @Test
    fun aClockThatGoesBackLocks() {
        assertEquals(LockState.Locked, back(hiddenAt = 1_000, shownAt = 999))
    }
}
