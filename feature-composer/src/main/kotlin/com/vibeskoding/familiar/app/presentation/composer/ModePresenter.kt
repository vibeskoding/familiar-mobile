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
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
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
    private val shown = MutableStateFlow(ModeState())
    private var reading: Job? = null

    val state: Flow<ModeState> = flow {
        // A session that is started again starts in its own mode.
        val asleep = ports.asleep(session).onEach { if (it) shown.update { old -> old.copy(known = null) } }
        emitAll(
            combine(shown, asleep) { state, sleeps -> if (sleeps) state.copy(known = null) else state }
                .distinctUntilChanged(),
        )
    }

    /** Whether the switch is proven for the program of this computer; else no control is shown (US-102.3). */
    val isOffered: Flow<Boolean> =
        flow { emitAll(ports.terminal().offered(session).map { GuardedAction.SwitchMode in it }) }

    /** Opens the picker with the mode the session is in now. */
    fun open() {
        if (shown.value.step != ModeStep.Closed) return
        go(ModeStep.Reading)
        reading = scope.launch {
            if (ports.asleep(session).first()) {
                go(ModeStep.Failed(ModeTrouble.NotRunning))
            } else {
                when (val read = ports.terminal().mode(session)) {
                    is Outcome.Success -> shown.value = ModeState(read.value, ModeStep.Choosing(read.value))
                    is Outcome.Failure -> fail(read.error)
                }
            }
        }
    }

    fun pick(target: SessionMode) {
        val current = (shown.value.step as? ModeStep.Choosing)?.current ?: return
        when (target) {
            current -> go(ModeStep.Closed)
            in ASKING_MODES -> switch(target, agreedToPass = null)
            else -> go(ModeStep.Confirming(target, passed = null))
        }
    }

    /** The person agreed to the question that is open. */
    fun confirm() {
        val asked = shown.value.step as? ModeStep.Confirming ?: return
        switch(asked.target, asked.passed)
    }

    /** Leaves the picker. A switch that runs goes on; its result is shown. */
    fun dismiss() {
        if (shown.value.step is ModeStep.Switching) return
        reading?.cancel()
        go(ModeStep.Closed)
    }

    private fun switch(target: SessionMode, agreedToPass: SessionMode?) {
        go(ModeStep.Switching(target))
        scope.launch {
            when (val done = ports.terminal().perform(session, GuardedFlow.SwitchMode(target, agreedToPass))) {
                is Outcome.Success -> shown.value = ModeState(target)

                is Outcome.Failure -> when (val error = done.error) {
                    is TypeError.PassesLooserMode -> go(ModeStep.Confirming(target, error.mode))
                    else -> fail(error)
                }
            }
        }
    }

    private fun go(step: ModeStep) = shown.update { it.copy(step = step) }

    /** After a failure the session may be in any mode. */
    private fun fail(error: TypeError) {
        shown.value = ModeState(known = null, ModeStep.Failed(troubleOf(error)))
    }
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
