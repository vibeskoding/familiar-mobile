package com.vibeskoding.familiar.app.presentation.approvals

import com.vibeskoding.familiar.core.approval.LockEvent
import com.vibeskoding.familiar.core.approval.LockState
import com.vibeskoding.familiar.core.approval.LockTransition
import com.vibeskoding.familiar.core.fsm.StateMachine
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.fold
import com.vibeskoding.familiar.core.settings.Settings
import com.vibeskoding.familiar.host.data.PhoneState
import com.vibeskoding.familiar.host.data.SettingsStore
import com.vibeskoding.familiar.host.security.AppLocker
import com.vibeskoding.familiar.host.security.PersonCheck
import com.vibeskoding.familiar.host.security.PersonCheckError
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** What the app shows in place of its content. */
sealed interface LockUi {
    /** The setting is not read yet: nothing of the app may show. */
    data object Unknown : LockUi

    data object Open : LockUi

    data class Locked(val problem: PersonCheckError?) : LockUi
}

/**
 * The app lock for the life of the process. [now] is the time since the phone started, asleep or not; a person cannot
 * set it. The lock never opens a card: every answer asks for the person again.
 *
 * A lock by hand is also kept in [phoneState], because the system may end the process at any time. It is read before
 * anything shows, and when it cannot be read the app is locked.
 */
class LockModel(
    private val settings: SettingsStore,
    private val phoneState: PhoneState,
    private val person: PersonCheck,
    private val now: () -> Long,
) : AppLocker {
    private val machine = StateMachine<LockState, LockEvent>(LockState.Locked(), LockTransition)
    private val problem = MutableStateFlow<PersonCheckError?>(null)
    private val storing = Mutex()
    private var isRestored = false

    /** Emits nothing before the stored lock was read, so whoever draws it starts with [LockUi.Unknown]. */
    val ui: Flow<LockUi> = flow {
        restore()
        emitAll(combine(settings.observe(Settings.appLock), machine.state, problem, ::uiOf))
    }.distinctUntilChanged()

    private fun uiOf(wanted: Boolean, state: LockState, problem: PersonCheckError?): LockUi = when (state) {
        is LockState.Open -> LockUi.Open
        is LockState.Locked -> if (wanted || state.asked) LockUi.Locked(problem) else LockUi.Open
    }

    private suspend fun restore() = storing.withLock {
        if (!isRestored) {
            val stored = phoneState.entries(NAMESPACE).first()
            if (stored.fold(onSuccess = { ASKED in it }, onFailure = { true })) machine.dispatch(LockEvent.LockNow)
            isRestored = true
        }
    }

    override suspend fun lockNow() {
        machine.dispatch(LockEvent.LockNow)
        store()
    }

    /** Stores what the lock is at this moment, so two changes at once can never leave an older one behind. */
    private suspend fun store() = withContext(NonCancellable) {
        storing.withLock {
            val asked = (machine.state.value as? LockState.Locked)?.asked == true
            phoneState.write(NAMESPACE, mapOf(ASKED to if (asked) "yes" else null))
        }
    }

    private suspend fun open() {
        machine.dispatch(LockEvent.Confirmed)
        store()
    }

    fun hidden() {
        machine.dispatch(LockEvent.Hidden(now()))
    }

    fun shown() {
        machine.dispatch(LockEvent.Shown(now()))
    }

    /** Asks the system to confirm the person; [reason] is shown by its prompt. */
    suspend fun unlock(reason: String) {
        when (val answer = person.confirm(reason)) {
            is Outcome.Failure -> problem.value = answer.error

            is Outcome.Success -> {
                problem.value = null
                open()
            }
        }
    }

    /** Turns the lock off, only when the phone itself has no screen lock that could ever open the app. */
    suspend fun turnOff() {
        if (problem.value == PersonCheckError.NotSetUp) {
            settings.set(Settings.appLock, false)
            open()
        }
    }

    private companion object {
        const val NAMESPACE = "app-lock"
        const val ASKED = "asked"
    }
}
