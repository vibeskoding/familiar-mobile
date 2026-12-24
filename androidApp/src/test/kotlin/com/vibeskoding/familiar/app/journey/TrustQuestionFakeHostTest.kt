package com.vibeskoding.familiar.app.journey

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.adapter.cli.driver.CliTerminals
import com.vibeskoding.familiar.adapter.cli.driver.SessionLocks
import com.vibeskoding.familiar.app.AndroidPlatform
import com.vibeskoding.familiar.app.AppGraph
import com.vibeskoding.familiar.app.presentation.terminal.TerminalModel
import com.vibeskoding.familiar.app.presentation.terminal.TerminalPhase
import com.vibeskoding.familiar.app.presentation.terminal.TerminalPorts
import com.vibeskoding.familiar.app.presentation.terminal.TerminalUi
import com.vibeskoding.familiar.app.presentation.terminal.TrustStep
import com.vibeskoding.familiar.core.driver.SessionMode
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.terminal.GuardedFlow
import com.vibeskoding.familiar.host.terminal.TerminalPlace
import com.vibeskoding.familiar.host.terminal.TypeError
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

private val WAIT = 60.seconds
private const val YES = "1"

/**
 * TE-39: with the question for trust on the screen of a session, no key of the app reaches the computer except the one
 * the person types after they read what it is about. A real SSH connection and a real terminal; the question is one of
 * the fake host with the words of the real one, so what the answer does to the hooks of the folder is not shown here.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class)
class TrustQuestionFakeHostTest {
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

    /** Starts a session that asks the question and returns it once the app lists it as waiting. */
    private suspend fun askingSession(): SessionRef {
        host.asks("Do you trust the files in this folder?", listOf("Yes, proceed", "No, exit"))
        host.sh("cd ~/work && claude --bg --name=demo -- 'first words'")
        phone.addComputer(host)
        return app.sessions.sessions()
            .mapNotNull { all -> all.firstOrNull { !it.row.waitingFor.isNullOrEmpty() }?.ref }
            .first()
    }

    /** The bytes that reached the open question, in hexadecimal. */
    private fun answersOnTheComputer(): List<String> = host.terminalEvents()
        .filter { "dialog-input" in it }
        .map { Regex(""""hex":"(\w*)"""").find(it)?.groupValues?.get(1).orEmpty() }

    @Test
    fun onlyThePersonAnswersTheQuestionForTrust() = runBlocking {
        withTimeout(WAIT) {
            val session = askingSession()
            refusesEveryKeyOfTheApp(session)

            val opener = CliTerminals(app.connections, app.sessions, SessionLocks())
            val ports = TerminalPorts(opener, app.connections, app.sessions, NoPhone)
            val model = TerminalModel(TerminalPlace.Session(session), ports, ::BlindDisplay)
            phone.scope.launch { model.run() }
            model.ui.first { it.trust == TrustStep.Explain }
            model.ui.first { it.phase == TerminalPhase.Live }
            model.typed(YES)
            model.typed("\r")
            assertEquals(TrustStep.Explain, model.ui.value.trust)
            assertEquals(emptyList(), answersOnTheComputer())

            model.trust.answer()
            model.typed(YES)
            model.ui.first { ui: TerminalUi -> ui.trust == TrustStep.Accepted }
            // Keys arrive in order, so one that had slipped out before would stand in front of this one.
            assertEquals(listOf("31"), answersOnTheComputer())
        }
    }

    private suspend fun refusesEveryKeyOfTheApp(session: SessionRef) {
        val refused = Outcome.Failure(TypeError.NotAtPrompt)
        assertEquals(refused, app.terminal.submit(session, YES))
        assertEquals(refused, app.terminal.interrupt(session))
        assertEquals(refused, app.terminal.perform(session, GuardedFlow.SwitchMode(SessionMode.PlanOnly)))
        assertEquals(emptyList(), answersOnTheComputer())
    }
}
