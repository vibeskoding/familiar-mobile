package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.core.driver.ModeCycle
import com.vibeskoding.familiar.core.driver.SessionMode
import com.vibeskoding.familiar.core.driver.loosestModeOnTheWay
import com.vibeskoding.familiar.host.terminal.GuardedFlow
import com.vibeskoding.familiar.host.terminal.TypeError
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds

/** A key that changed nothing on the screen after this long is taken as lost. */
private val CHANGE_LIMIT = 2500.milliseconds

/** The target is read once more after this pause, so that a late key cannot leave another mode behind. */
private val CONFIRM_PAUSE = 300.milliseconds

/** One full turn, and one key more for one that was lost. */
private val MAX_PRESSES = SessionMode.entries.size + 1

/** Steps a session from mode to mode, reading the mode before every key. */
internal class ModeDrive(private val session: AttachedSession, private val cycle: ModeCycle?) {
    suspend fun current(): SessionMode = session.prompt().mode ?: stop(TypeError.UnknownScreen)

    /**
     * Refused before any key when the way passes a looser mode the person did not agree to by name, or when a turn
     * runs: in a permission dialog the mode key allows more than the person saw. [confirmIdle] asks the list just before
     * the first key and stops the drive when it says no.
     */
    suspend fun switch(flow: GuardedFlow.SwitchMode, confirmIdle: suspend () -> Unit) {
        val prompt = session.prompt()
        if (prompt.isWorking) stop(TypeError.TurnRuns)
        val start = prompt.mode ?: stop(TypeError.UnknownScreen)
        if (start == flow.mode) return
        val passed = loosestModeOnTheWay(start, flow.mode, cycle, offered = null)
        if (passed != null && passed != flow.agreedToPass) stop(TypeError.PassesLooserMode(passed))
        confirmIdle()
        // A cancel half way would leave the session in a mode nobody chose. The keys and the waits are bounded.
        withContext(NonCancellable) { walk(start, flow.mode) }
    }

    private suspend fun walk(start: SessionMode, target: SessionMode) {
        var mode = start
        var lost = 0
        repeat(MAX_PRESSES) {
            val before = mode
            session.press(DriverKey.NextMode) { screen ->
                promptScreenOf(screen)?.let { it.mode == before && !it.isWorking } == true
            }
            val next = session.await(CHANGE_LIMIT) { screen ->
                promptScreenOf(screen)?.mode?.takeIf { shown -> shown != before }
            }
            when {
                next == null -> if (++lost > 1) stop(TypeError.Uncertain)
                next == target -> return confirm(target)
                next == start -> stop(TypeError.NotOffered)
                else -> mode = next
            }
        }
        stop(TypeError.Uncertain)
    }

    private suspend fun confirm(target: SessionMode) {
        delay(CONFIRM_PAUSE)
        if (session.now(::promptScreenOf)?.mode != target) stop(TypeError.Uncertain)
    }
}
