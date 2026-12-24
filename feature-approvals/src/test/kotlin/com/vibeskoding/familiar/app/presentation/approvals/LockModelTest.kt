package com.vibeskoding.familiar.app.presentation.approvals

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.settings.Settings
import com.vibeskoding.familiar.host.data.PhoneState
import com.vibeskoding.familiar.host.fake.InMemoryPhoneState
import com.vibeskoding.familiar.host.fake.InMemorySettings
import com.vibeskoding.familiar.host.repository.RepositoryError
import com.vibeskoding.familiar.host.security.PersonCheck
import com.vibeskoding.familiar.host.security.PersonCheckError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LockModelTest {
    private val settings = InMemorySettings()
    private var answer: Outcome<Unit, PersonCheckError> = Outcome.Success(Unit)
    private val phoneState = InMemoryPhoneState()
    private val lock = started()

    /** The model of a new process on the same phone. */
    private fun started(state: PhoneState = phoneState) = LockModel(settings, state, PersonCheck { answer }) { 0L }

    private suspend fun ui(): LockUi = lock.ui.first()

    @Test
    fun aFreshInstallIsLockedAndOpensOnlyWithThePerson() = runTest {
        assertEquals(LockUi.Locked(null), ui())
        answer = Outcome.Failure(PersonCheckError.Cancelled)
        lock.unlock("why")
        assertEquals(LockUi.Locked(CardProblem.NotConfirmed), ui())
        answer = Outcome.Success(Unit)
        lock.unlock("why")
        assertEquals(LockUi.Open, ui())
    }

    @Test
    fun lockNowLocksAlsoWhenTheAppLockIsOff() = runTest {
        settings.set(Settings.appLock, false)
        assertEquals(LockUi.Open, ui())
        lock.hidden()
        lock.lockNow()
        lock.shown()
        assertEquals(LockUi.Locked(null), ui())
        lock.unlock("why")
        assertEquals(LockUi.Open, ui())
    }

    @Test
    fun aLockByHandOutlivesTheProcessAlsoWhenTheAppLockIsOff() = runTest {
        settings.set(Settings.appLock, false)
        lock.lockNow()
        val next = started()
        assertEquals(LockUi.Locked(null), next.ui.first())
        answer = Outcome.Failure(PersonCheckError.Cancelled)
        next.unlock("why")
        assertEquals(LockUi.Locked(null), started().ui.first())
        answer = Outcome.Success(Unit)
        next.unlock("why")
        assertEquals(LockUi.Open, next.ui.first())
        assertEquals(LockUi.Open, started().ui.first())
    }

    @Test
    fun aStateThatCannotBeReadIsLocked() = runTest {
        settings.set(Settings.appLock, false)
        val unreadable = object : PhoneState by phoneState {
            override fun entries(namespace: String): Flow<Outcome<Map<String, String>, RepositoryError>> =
                flowOf(Outcome.Failure(RepositoryError.Unavailable("broken")))
        }
        assertEquals(LockUi.Locked(null), started(unreadable).ui.first())
    }

    @Test
    fun nothingShowsBeforeTheStoredLockWasRead() = runTest {
        settings.set(Settings.appLock, false)
        val silent = object : PhoneState by phoneState {
            override fun entries(namespace: String): Flow<Outcome<Map<String, String>, RepositoryError>> = emptyFlow()
        }
        val shown = runCatching { started(silent).ui.first() }
        assertTrue(shown.isFailure, "$shown")
    }

    @Test
    fun onlyAPhoneWithoutAScreenLockMayTurnTheLockOffHere() = runTest {
        lock.lockNow()
        lock.turnOff()
        assertEquals(LockUi.Locked(null), ui())
        val problems = mapOf(
            PersonCheckError.Cancelled to CardProblem.NotConfirmed,
            PersonCheckError.LockedOut to CardProblem.LockedOut,
        )
        problems.forEach { (error, problem) ->
            answer = Outcome.Failure(error)
            lock.unlock("why")
            lock.turnOff()
            assertEquals(LockUi.Locked(problem), ui())
        }
        answer = Outcome.Failure(PersonCheckError.NotSetUp)
        lock.unlock("why")
        lock.turnOff()
        assertEquals(LockUi.Open, ui())
        assertEquals(false, settings.observe(Settings.appLock).first())
    }
}
