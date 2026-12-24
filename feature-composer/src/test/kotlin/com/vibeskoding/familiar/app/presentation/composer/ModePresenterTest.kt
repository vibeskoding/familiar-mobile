package com.vibeskoding.familiar.app.presentation.composer

import com.vibeskoding.familiar.app.composer.TEST_PID
import com.vibeskoding.familiar.app.composer.TestServices
import com.vibeskoding.familiar.app.composer.composerPorts
import com.vibeskoding.familiar.app.composer.entryOf
import com.vibeskoding.familiar.app.composer.testSession
import com.vibeskoding.familiar.core.driver.SessionMode
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.terminal.GuardedFlow
import com.vibeskoding.familiar.host.terminal.SeenMode
import com.vibeskoding.familiar.host.terminal.TypeError
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class ModePresenterTest {
    private class Rig(private val test: TestScope) {
        val services = TestServices(test.backgroundScope, { 0L })
        val presenter = ModePresenter(testSession, services.composerPorts(), test.backgroundScope)
        val switches get() = services.terminal.performed.map { it.second }

        suspend fun state(): ModeState {
            test.runCurrent()
            return presenter.state.first()
        }

        suspend fun step(): ModeStep = state().step

        fun open() {
            presenter.open()
            test.runCurrent()
        }
    }

    private fun switchTo(mode: SessionMode, agreed: SessionMode? = null) = GuardedFlow.SwitchMode(mode, agreed)

    @Test
    fun nothingIsKnownUntilThePersonAsks() = runTest {
        val rig = Rig(this)
        assertEquals(ModeState(), rig.state())
        rig.services.terminal.mode = SessionMode.PlanOnly
        rig.open()
        assertEquals(ModeState(SessionMode.PlanOnly, ModeStep.Choosing(SessionMode.PlanOnly)), rig.state())
        rig.presenter.dismiss()
        assertEquals(ModeState(SessionMode.PlanOnly), rig.state())
        assertEquals(emptyList(), rig.switches)
    }

    @Test
    fun aModeThatAsksIsSwitchedAtOnceAndTheCurrentOneNotAtAll() = runTest {
        val rig = Rig(this)
        rig.services.terminal.mode = SessionMode.EditFreely
        rig.open()
        rig.presenter.pick(SessionMode.EditFreely)
        assertEquals(ModeStep.Closed, rig.step())
        rig.open()
        rig.presenter.pick(SessionMode.AskFirst)
        assertEquals(ModeState(SessionMode.AskFirst), rig.state())
        assertEquals(listOf<GuardedFlow>(switchTo(SessionMode.AskFirst)), rig.switches)
    }

    @Test
    fun aModeThatActsAloneNeedsTheWordOfThePerson() = runTest {
        for (mode in listOf(SessionMode.EditFreely, SessionMode.Auto, SessionMode.Bypass)) {
            val rig = Rig(this)
            rig.open()
            rig.presenter.pick(mode)
            assertEquals(ModeStep.Confirming(mode, passed = null), rig.step())
            rig.presenter.dismiss()
            assertEquals(emptyList(), rig.switches, "$mode")
            rig.open()
            rig.presenter.pick(mode)
            rig.presenter.confirm()
            assertEquals(ModeState(mode), rig.state())
            assertEquals(listOf<GuardedFlow>(switchTo(mode)), rig.switches)
        }
    }

    @Test
    fun aLooserModeOnTheWayIsAskedForByName() = runTest {
        val rig = Rig(this)
        rig.services.terminal.switchAnswers += Outcome.Failure(TypeError.PassesLooserMode(SessionMode.Bypass))
        rig.open()
        rig.presenter.pick(SessionMode.PlanOnly)
        assertEquals(ModeStep.Confirming(SessionMode.PlanOnly, SessionMode.Bypass), rig.step())
        rig.presenter.confirm()
        assertEquals(ModeState(SessionMode.PlanOnly), rig.state())
        val expected = listOf<GuardedFlow>(
            switchTo(SessionMode.PlanOnly),
            switchTo(SessionMode.PlanOnly, agreed = SessionMode.Bypass),
        )
        assertEquals(expected, rig.switches)
    }

    @Test
    fun afterAFailureNoModeIsClaimed() = runTest {
        val failures = mapOf(
            TypeError.Uncertain to ModeTrouble.Uncertain,
            TypeError.NotOffered to ModeTrouble.NotOffered,
            TypeError.NotAtPrompt to ModeTrouble.NotAtPrompt,
            TypeError.TurnRuns to ModeTrouble.TurnRuns,
            TypeError.HeldElsewhere to ModeTrouble.HeldElsewhere,
            TypeError.UnknownScreen to ModeTrouble.UnknownScreen,
            TypeError.Host(HostError.NotConnected) to ModeTrouble.HostFailed,
        )
        for ((error, trouble) in failures) {
            val rig = Rig(this)
            rig.open()
            rig.services.terminal.switchAnswers += Outcome.Failure(error)
            rig.presenter.pick(SessionMode.PlanOnly)
            assertEquals(ModeState(known = null, ModeStep.Failed(trouble)), rig.state())
        }
    }

    @Test
    fun aSessionWithoutAProcessHasNoModeToRead() = runTest {
        val rig = Rig(this)
        rig.open()
        rig.presenter.dismiss()
        rig.services.sessions.current.value = listOf(entryOf(pid = null))
        assertNull(rig.state().known)
        rig.open()
        assertEquals(ModeStep.Failed(ModeTrouble.NotRunning), rig.step())
    }

    @Test
    fun aModeSeenWhileAMessageWasSentIsKnownForThatProcessOnly() = runTest {
        val rig = Rig(this)
        rig.services.terminal.seen.value = SeenMode(SessionMode.Bypass, TEST_PID)
        assertEquals(ModeState(SessionMode.Bypass), rig.state())
        rig.services.sessions.current.value = listOf(entryOf(TEST_PID + 1))
        assertNull(rig.state().known, "a session that was started again starts in its own mode")
    }

    @Test
    fun anUnprovenProgramGetsNoControl() = runTest {
        val rig = Rig(this)
        rig.services.terminal.actions.value = emptySet()
        assertFalse(rig.presenter.isOffered.first())
    }
}
