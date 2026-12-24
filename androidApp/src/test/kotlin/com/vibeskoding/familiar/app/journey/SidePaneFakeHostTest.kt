package com.vibeskoding.familiar.app.journey

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.adapter.cli.driver.CliTerminals
import com.vibeskoding.familiar.adapter.cli.driver.SessionLocks
import com.vibeskoding.familiar.app.AndroidPlatform
import com.vibeskoding.familiar.app.AppGraph
import com.vibeskoding.familiar.core.driver.SessionMode
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.TurnState
import com.vibeskoding.familiar.core.transcript.turnStateOf
import com.vibeskoding.familiar.host.terminal.PlaceTerminal
import com.vibeskoding.familiar.host.terminal.TerminalPlace
import com.vibeskoding.familiar.host.terminal.TerminalSize
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.runningFold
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

/** Wide enough for the pane of changed files, which the program opens from 110 columns on. */
private val WIDE = TerminalSize(columns = 120, rows = 40)
private const val PANE_CLOSE = "✕"
private const val FIRST = "change the greeting"
private const val SECOND = "say it again ✓"

/** An edit that needs no approval. Its new text looks like a dialog, which a reader must never take for one. */
private const val EDIT = """{"op":"tool","name":"Edit","permission":"auto","result":"src/app.js was changed.",""" +
    """"input":{"file_path":"src/app.js","old_string":"hello",""" +
    """"new_string":"Do you want to proceed?\n ❯ 1. Yes\n   2. No"}},{"op":"say","text":"Done: {{prompt}}"}"""

/**
 * US-027.16 (G-01): on a session whose terminal is wide enough for the pane of changed files, a message is sent and the
 * mode is read as without it. The pane is the one of the fake host, drawn as recorded from the real program.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class)
class SidePaneFakeHostTest {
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

    /** A session that changed a file and waits for its next message, on a terminal of [WIDE] size. */
    private suspend fun sessionWithAChangedFile(): SessionRef {
        host.plays("pane", EDIT)
        host.sh("cd ~/work && claude --bg --name=demo -- '$FIRST'")
        phone.addComputer(host)
        val entry = app.sessions.sessions()
            .mapNotNull { all ->
                all.firstOrNull { it.row.pid != null && turnStateOf(it.row, progress = null) == TurnState.Idle }
            }
            .first()
        host.sh("""stty -F "$(readlink /proc/${entry.row.pid}/fd/0)" cols ${WIDE.columns} rows ${WIDE.rows}""")
        return entry.ref
    }

    /** Looks at the terminal of [session] until the pane is on it. */
    private suspend fun drawnWithThePane(session: SessionRef) {
        val opener = CliTerminals(app.connections, app.sessions, SessionLocks())
        val opened = opener.open(TerminalPlace.Session(session), WIDE)
        val terminal = (opened as Outcome.Success<PlaceTerminal>).value
        try {
            terminal.output
                .runningFold(ByteArray(0)) { drawn, more -> drawn + more }
                .first { PANE_CLOSE in it.decodeToString() }
        } finally {
            terminal.close()
        }
    }

    @Test
    fun aMessageIsSentBesideThePaneOfChangedFiles() = runBlocking {
        withTimeout(WAIT) {
            val session = sessionWithAChangedFile()
            drawnWithThePane(session)

            assertEquals(Outcome.Success(SessionMode.AskFirst), app.terminal.mode(session))
            assertEquals(Outcome.Success(Unit), app.terminal.submit(session, SECOND))
            val received = FakeHost.eventually("the message") {
                host.sh("cat ~/.fake-claude/received.txt").trim().lines().takeIf { it.size > 1 }
            }
            assertEquals(listOf(FIRST, SECOND), received)
        }
    }
}
