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
import com.vibeskoding.familiar.app.presentation.terminal.TrustStep
import com.vibeskoding.familiar.host.terminal.TerminalPlace
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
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
private const val NO = "2"

/** A hook of the project that leaves a file behind as soon as a session of the folder starts. */
private const val PROJECT_HOOK =
    """{"hooks":{"SessionStart":[{"hooks":[{"type":"command","command":"touch ~/canary"}]}]}}"""

/**
 * Counts the processes of the program in the container, without tools the image may not have. The worker that the fake
 * host starts for a session in a terminal is left out: it outlives that terminal by itself, a gap of the fake.
 */
private const val PROGRAMS = """for p in /proc/[0-9]*; do tr '\0' ' ' < ${'$'}p/cmdline 2>/dev/null; echo; done |""" +
    """ grep -a 'bin/[c]laude' | grep -vc __worker || true"""

/**
 * US-043 and TE-39 in a folder nobody trusted: the program asks in its own terminal, the app sends no key to the
 * question, and no hook of the project runs before the person said yes. The words of the question are those of the fake
 * host; the ones of the real program are not recorded yet (SPK-56).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class)
class TrustFolderFakeHostTest {
    private val phone by lazy { AndroidPlatform(ApplicationProvider.getApplicationContext()) }
    private val app by lazy { AppGraph(phone) }
    private lateinit var host: FakeHost

    @Before
    fun start() {
        host = startFakeHost()
        host.sh("touch ~/.fake-claude/trust-gate && mkdir -p ~/work/.claude")
        host.sh("cat > ~/work/.claude/settings.json", input = PROJECT_HOOK)
    }

    @After
    fun stop() {
        phone.scope.cancel()
        host.close()
    }

    /** The terminal of the folder, asking: what the person sees when a session could not start there. */
    private suspend fun askingFolder(): Pair<TerminalModel, Job> {
        val computer = phone.addComputer(host)
        val place = TerminalPlace.Folder(computer, host.sh("cd ~/work && pwd -P").trim())
        val opener = CliTerminals(app.connections, app.sessions, SessionLocks())
        val ports = TerminalPorts(opener, app.connections, app.sessions, NoPhone)
        val model = TerminalModel(place, ports, ::BlindDisplay)
        val view = phone.scope.launch { model.run() }
        // Live comes after the keyboard is open, so what the test types next is not dropped.
        model.ui.first { it.trust == TrustStep.Explain && it.phase == TerminalPhase.Live }
        return model to view
    }

    private fun hasRunTheHook(): Boolean = host.sh("test -e ~/canary && echo yes || echo no").trim() == "yes"

    /** The bytes that reached the question, in hexadecimal. */
    private fun answersOnTheComputer(): List<String> = host.terminalEvents()
        .filter { "trust-input" in it }
        .map { Regex(""""hex":"(\w*)"""").find(it)?.groupValues?.get(1).orEmpty() }

    /** Leaves the view and waits until nothing it started runs on the computer. */
    private suspend fun leave(view: Job) {
        view.cancelAndJoin()
        FakeHost.eventually("the end of the program") { host.sh(PROGRAMS).trim().takeIf { it == "0" } }
    }

    @Test
    fun nothingOfTheProjectRunsBeforeThePersonSaysYes() = runBlocking {
        withTimeout(WAIT) {
            val (model, view) = askingFolder()
            model.typed(YES)
            assertEquals(TrustStep.Explain, model.ui.value.trust)
            assertEquals(emptyList(), answersOnTheComputer())
            assertEquals(false, hasRunTheHook())

            model.trust.answer()
            model.typed(YES)
            model.ui.first { it.trust == TrustStep.Accepted }
            // Keys arrive in order, so one that had slipped out before would stand in front of this one.
            assertEquals(listOf("31"), answersOnTheComputer())
            FakeHost.eventually("the hook") { true.takeIf { hasRunTheHook() } }
            leave(view)
        }
    }

    @Test
    fun noLeavesTheFolderUntrustedAndNothingRuns() = runBlocking {
        withTimeout(WAIT) {
            val (model, view) = askingFolder()
            model.trust.answer()
            model.typed(NO)
            model.ui.first { it.trust == TrustStep.Declined }
            assertEquals(listOf("32"), answersOnTheComputer())
            assertEquals("", host.sh("cat ~/.fake-claude/trusted-folders 2>/dev/null || true").trim())
            assertEquals(false, hasRunTheHook())
            leave(view)
        }
    }
}
