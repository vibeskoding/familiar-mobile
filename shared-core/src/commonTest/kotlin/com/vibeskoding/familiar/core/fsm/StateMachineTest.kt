package com.vibeskoding.familiar.core.fsm

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals

class StateMachineTest {
    private sealed interface Door : FsmState {
        data object Closed : Door
        data object Open : Door
        data class Locked(val attempts: Int) : Door
    }

    private enum class Action { Open, Close, Lock, Unlock }

    private val transition = Transition<Door, Action> { state, action ->
        when (state) {
            Door.Closed -> when (action) {
                Action.Open -> Door.Open
                Action.Lock -> Door.Locked(attempts = 0)
                Action.Close, Action.Unlock -> state
            }

            Door.Open -> if (action == Action.Close) Door.Closed else state

            is Door.Locked -> when (action) {
                Action.Unlock -> Door.Closed
                Action.Open -> Door.Locked(state.attempts + 1)
                Action.Close, Action.Lock -> state
            }
        }
    }

    @Test
    fun startsInTheInitialState() {
        assertEquals(Door.Closed, StateMachine(Door.Closed, transition).state.value)
    }

    @Test
    fun dispatchReturnsAndPublishesTheNextState() {
        val machine = StateMachine(Door.Closed, transition)
        assertEquals(Door.Open, machine.dispatch(Action.Open))
        assertEquals(Door.Open, machine.state.value)
        assertEquals(Door.Closed, machine.dispatch(Action.Close))
    }

    @Test
    fun anEventThatDoesNotApplyKeepsTheState() {
        val machine = StateMachine(Door.Open, transition)
        assertEquals(Door.Open, machine.dispatch(Action.Unlock))
    }

    @Test
    fun eventsCarryStateThroughALongSequence() {
        val machine = StateMachine<Door, Action>(Door.Closed, transition)
        machine.dispatch(Action.Lock)
        machine.dispatch(Action.Open)
        machine.dispatch(Action.Open)
        assertEquals(Door.Locked(attempts = 2), machine.state.value)
        assertEquals(Door.Closed, machine.dispatch(Action.Unlock))
    }

    private data class Count(val n: Int) : FsmState

    private suspend fun dispatchConcurrently(
        machine: StateMachine<Count, Unit>,
        dispatcher: CoroutineDispatcher = Dispatchers.Default,
    ) = withContext(dispatcher) {
        (1..CONCURRENT_EVENTS).map { async { machine.dispatch(Unit) } }.awaitAll()
    }

    @Test
    fun concurrentDispatchesNeverLoseAnUpdate() = runTest {
        val machine = StateMachine<Count, Unit>(Count(0)) { state, _ -> Count(state.n + 1) }
        dispatchConcurrently(machine)
        assertEquals(CONCURRENT_EVENTS, machine.state.value.n)
    }

    private companion object {
        const val CONCURRENT_EVENTS = 2_000
    }
}
