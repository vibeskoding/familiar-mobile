package com.vibeskoding.familiar.app.presentation.computers

import com.vibeskoding.familiar.core.computer.ComputerForm
import com.vibeskoding.familiar.core.computer.SetupContact
import com.vibeskoding.familiar.core.computer.SetupEvent
import com.vibeskoding.familiar.core.computer.SetupStep
import com.vibeskoding.familiar.core.computer.after
import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.fsm.StateMachine
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.computer.SetupProgress
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch

/** Leads the person from nothing to a connected computer (US-010; pattern: MVVM over a finite state machine). */
class SetupModel(
    private val computers: ComputersModel,
    private val connections: ConnectionsModel,
    private val progress: SetupProgress,
    /** Whether there is a page on which approval cards are set up; without one the wizard has one step less. */
    val hasApprovals: Boolean,
) {
    private val machine = StateMachine<SetupStep, SetupEvent>(SetupStep.Hello) { step, event -> step.after(event) }

    val step: StateFlow<SetupStep> = machine.state

    val isDone: Flow<Boolean> = progress.isDone

    /** What the person typed for the computer that is being set up, for the way back to the form. */
    var typed: ComputerForm = ComputerForm()
        private set

    /** Follows the computer that is being set up until it is cancelled. It goes on with one from an earlier start. */
    suspend fun run() {
        val saved = computers.state.filterIsInstance<ComputersState.Loaded>().first().computers.firstOrNull()
        if (saved != null) {
            typed = with(saved.address) { ComputerForm(saved.label, host, port.toString(), username) }
            machine.dispatch(SetupEvent.Saved(saved.id))
        }
        step.map { it.unfinishedComputer }.distinctUntilChanged().collectLatest { id -> id?.let { follow(it) } }
    }

    private suspend fun follow(computerId: Long): Unit = coroutineScope {
        launch { connections.connect(computerId) }
        connections.details(computerId).mapNotNull { it?.let(::contactOf) }.distinctUntilChanged()
            .collect { machine.dispatch(SetupEvent.Reached(it)) }
    }

    fun start() {
        machine.dispatch(SetupEvent.Start)
    }

    suspend fun save(form: ComputerForm): SaveResult {
        typed = form
        return computers.save(form).also { result ->
            if (result is SaveResult.Saved) machine.dispatch(SetupEvent.Saved(result.computer.id))
        }
    }

    /** Back to the form also forgets the computer, which never let this phone in; what was typed is there again. */
    suspend fun back() {
        val computerId = step.value.unfinishedComputer
        machine.dispatch(SetupEvent.Back)
        if (computerId != null) computers.remove(computerId)
    }

    /** The person goes on from the check-up. */
    fun checked() {
        machine.dispatch(SetupEvent.Checked)
        if (!hasApprovals) approvalsSettled()
    }

    /** The person goes on from the approval cards, with or without them. */
    fun approvalsSettled() {
        machine.dispatch(SetupEvent.ApprovalsSettled)
    }

    /** The person has read the last step. `false` when that could not be stored. */
    suspend fun finish(): Boolean = progress.finish() is Outcome.Success
}

private val SetupStep.unfinishedComputer: Long?
    get() = when (this) {
        is SetupStep.Identity -> computerId

        is SetupStep.Key -> computerId

        SetupStep.Hello, SetupStep.AddComputer, is SetupStep.CheckUp, is SetupStep.Approvals, is SetupStep.Done,
        -> null
    }

/** While it still dials or waits, nothing is known, and the wizard stays where it is. */
private fun contactOf(ui: ComputerDetailsUi): SetupContact? = when (ui.blocker) {
    is ConnectionBlocker.VerifyIdentity, is ConnectionBlocker.IdentityChanged -> SetupContact.AsksIdentity
    ConnectionBlocker.AllowPhone -> SetupContact.NeedsKey
    is ConnectionBlocker.OutdatedServer, ConnectionBlocker.NoPhoneKey -> null
    null -> SetupContact.Connected.takeIf { ui.state is ConnectionState.Online }
}
