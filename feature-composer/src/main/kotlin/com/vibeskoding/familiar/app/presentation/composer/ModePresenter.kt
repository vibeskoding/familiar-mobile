package com.vibeskoding.familiar.app.presentation.composer

import com.vibeskoding.familiar.core.driver.SessionMode
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.composer.ComposerPorts
import com.vibeskoding.familiar.host.terminal.GuardedAction
import com.vibeskoding.familiar.host.terminal.GuardedFlow
import com.vibeskoding.familiar.host.terminal.TypeError
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Modes that ask before they act, so nobody has to agree to them. */
private val ASKING_MODES = setOf(SessionMode.AskFirst, SessionMode.PlanOnly)

/**
 * Reads and switches the permission mode of one [session] (US-102). It attaches to the session only when the person
 * opens the picker, and every looser mode needs the person's word, the ones on the way included. A switch that began
 * is finished in [scope] even when the screen is left, because half a switch is a mode nobody chose.
 */
internal class ModePresenter(
    private val session: SessionRef,
    private val ports: ComposerPorts,
    private val scope: CoroutineScope,
) {
    private val step = MutableStateFlow<ModeStep>(ModeStep.Closed)
    private var reading: Job? = null

    /** The mode the phone saw last, for as long as the same process runs the session (US-129). */
    private val known: Flow<SessionMode?> = flow {
        val pid = ports.sessions().session(session).map { it?.row?.pid }
        emitAll(ports.terminal().seenMode(session).combine(pid) { seen, now -> seen?.mode.takeIf { seen?.pid == now } })
    }

    val state: Flow<ModeState> = known.combine(step, ::ModeState).distinctUntilChanged()

    /** Whether the switch is proven for the program of this computer; else no control is shown (US-102.3). */
    val isOffered: Flow<Boolean> =
        flow { emitAll(ports.terminal().offered(session).map { GuardedAction.SwitchMode in it }) }

    /** Opens the picker with the mode the session is in now. */
    fun open() {
        if (step.value != ModeStep.Closed) return
        go(ModeStep.Reading)
        reading = scope.launch {
            if (ports.asleep(session).first()) {
                go(ModeStep.Failed(ModeTrouble.NotRunning))
            } else {
                when (val read = ports.terminal().mode(session)) {
                    is Outcome.Success -> go(ModeStep.Choosing(read.value))
                    is Outcome.Failure -> fail(read.error)
                }
            }
        }
    }

    fun pick(target: SessionMode) {
        val current = (step.value as? ModeStep.Choosing)?.current ?: return
        when {
            target == current -> go(ModeStep.Closed)
            target in ASKING_MODES -> switch(target, agreedToPass = null)
            else -> go(ModeStep.Confirming(target, passed = null))
        }
    }

    /** The person agreed to the question that is open. */
    fun confirm() {
        val asked = step.value as? ModeStep.Confirming ?: return
        switch(asked.target, asked.passed)
    }

    /** Leaves the picker. A switch that runs goes on; its result is shown. */
    fun dismiss() {
        if (step.value is ModeStep.Switching) return
        reading?.cancel()
        go(ModeStep.Closed)
    }

    private fun switch(target: SessionMode, agreedToPass: SessionMode?) {
        go(ModeStep.Switching(target))
        scope.launch {
            when (val done = ports.terminal().perform(session, GuardedFlow.SwitchMode(target, agreedToPass))) {
                is Outcome.Success -> go(ModeStep.Closed)
                is Outcome.Failure -> refused(target, done.error)
            }
        }
    }

    /** A looser mode on the way is asked about; every other error ends the switch. */
    private fun refused(target: SessionMode, error: TypeError) {
        if (error is TypeError.PassesLooserMode) go(ModeStep.Confirming(target, error.mode)) else fail(error)
    }

    private fun go(next: ModeStep) {
        step.value = next
    }

    private fun fail(error: TypeError) = go(ModeStep.Failed(troubleOf(error)))
}

private fun troubleOf(error: TypeError): ModeTrouble = when (error) {
    TypeError.NotAtPrompt, is TypeError.TypedElsewhere -> ModeTrouble.NotAtPrompt
    TypeError.TurnRuns -> ModeTrouble.TurnRuns
    TypeError.HeldElsewhere -> ModeTrouble.HeldElsewhere
    TypeError.NotOffered -> ModeTrouble.NotOffered
    TypeError.UnknownScreen, TypeError.NothingToType -> ModeTrouble.UnknownScreen
    TypeError.Uncertain, is TypeError.PassesLooserMode -> ModeTrouble.Uncertain
    is TypeError.Host -> ModeTrouble.HostFailed
}
