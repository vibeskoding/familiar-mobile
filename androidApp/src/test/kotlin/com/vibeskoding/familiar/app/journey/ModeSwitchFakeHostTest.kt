package com.vibeskoding.familiar.app.journey

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.AndroidPlatform
import com.vibeskoding.familiar.app.AppGraph
import com.vibeskoding.familiar.core.driver.SessionMode
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.TurnState
import com.vibeskoding.familiar.core.transcript.turnStateOf
import com.vibeskoding.familiar.host.terminal.GuardedFlow
import com.vibeskoding.familiar.host.terminal.TypeError
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

private val SWITCHING = 120.seconds
private const val EVERY_MODE = "default,acceptEdits,plan,bypassPermissions,auto"

/**
 * TE-97 and demo step 2.8: the mode switch of the guarded driver over a real SSH connection and a real terminal. The
 * modes and their order are those of the fake host, which draws them as recorded for 2.1.348.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class)
class ModeSwitchFakeHostTest {
    private val phone by lazy { AndroidPlatform(ApplicationProvider.getApplicationContext()) }
    private val app by lazy { AppGraph(phone) }
    private lateinit var host: FakeHost

    @Before
    fun start() {
        host = startFakeHost()
    }

    @After
    fun stop() {
        phone.scope.cancel()
        host.close()
    }

    /** A session that waits for its next message and steps through [modes]. */
    private suspend fun idleSession(modes: String): SessionRef {
        host.sh("cd ~/work && FAKE_CLAUDE_MODES=$modes claude --bg --name=demo -- 'first words'")
        phone.addComputer(host)
        return app.sessions.sessions()
            .mapNotNull { all ->
                all.firstOrNull { it.row.pid != null && turnStateOf(it.row, progress = null) == TurnState.Idle }
            }
            .first()
            .ref
    }

    private suspend fun switch(session: SessionRef, to: SessionMode, agreedToPass: SessionMode? = null) =
        app.terminal.perform(session, GuardedFlow.SwitchMode(to, agreedToPass))

    @Test
    fun aSwitchNeverPassesALooserModeThatThePersonDidNotNameAndEndsInTheModeAsked() = runBlocking {
        withTimeout(SWITCHING) {
            val session = idleSession(EVERY_MODE)
            assertEquals(Outcome.Success(SessionMode.AskFirst), app.terminal.mode(session))

            assertEquals(Outcome.Success(Unit), switch(session, SessionMode.EditFreely))
            assertEquals(Outcome.Success(SessionMode.EditFreely), app.terminal.mode(session))

            val refused = Outcome.Failure(TypeError.PassesLooserMode(SessionMode.Bypass))
            assertEquals(refused, switch(session, SessionMode.Auto))
            assertEquals(Outcome.Success(SessionMode.EditFreely), app.terminal.mode(session))

            assertEquals(Outcome.Success(Unit), switch(session, SessionMode.Auto, SessionMode.Bypass))
            assertEquals(Outcome.Success(SessionMode.Auto), app.terminal.mode(session))

            assertEquals(Outcome.Success(Unit), switch(session, SessionMode.PlanOnly))
            assertEquals(Outcome.Success(SessionMode.PlanOnly), app.terminal.mode(session))
        }
    }

    @Test
    fun aModeTheSessionDoesNotHaveIsNotOfferedAndTheModeStaysAsItWas() = runBlocking {
        withTimeout(SWITCHING) {
            val session = idleSession("default,acceptEdits,plan")

            val outcome = switch(session, SessionMode.Bypass, SessionMode.Bypass)

            assertEquals(Outcome.Failure(TypeError.NotOffered), outcome)
            assertEquals(Outcome.Success(SessionMode.AskFirst), app.terminal.mode(session))
        }
    }
}
