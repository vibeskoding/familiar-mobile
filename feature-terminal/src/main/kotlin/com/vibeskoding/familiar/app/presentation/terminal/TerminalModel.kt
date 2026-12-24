package com.vibeskoding.familiar.app.presentation.terminal

import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.core.result.mapError
import com.vibeskoding.familiar.core.terminal.OutputFilter
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.session.SessionDirectory
import com.vibeskoding.familiar.host.session.WakeError
import com.vibeskoding.familiar.host.terminal.DisplayEvents
import com.vibeskoding.familiar.host.terminal.OpenError
import com.vibeskoding.familiar.host.terminal.PhoneActions
import com.vibeskoding.familiar.host.terminal.PlaceTerminal
import com.vibeskoding.familiar.host.terminal.TerminalDisplay
import com.vibeskoding.familiar.host.terminal.TerminalOpener
import com.vibeskoding.familiar.host.terminal.TerminalPlace
import com.vibeskoding.familiar.host.terminal.TerminalSize
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** A size counts once the view kept it this long: a turning phone or a moving divider passes many (US-041.5). */
internal val RESIZE_QUIET = 150.milliseconds

/** Pause before a terminal is opened again, while a broken connection may still be listed as live. */
internal val REOPEN_PAUSE = 1.seconds

/**
 * Puts the leftovers of the last program aside before the next one draws: the normal screen, then the soft reset that
 * restores every mode. The scrollback stays.
 */
private const val SOFT_RESET = "\u001B[?1049l\u001B[!p"

/** The one refusal the person can end here, by starting the session. */
private val NOT_RUNNING = TerminalPhase.Refused(TerminalProblem.NotRunning)

/** The ports of a [TerminalModel]; [sessions] starts a session that does not run. */
class TerminalPorts(
    val opener: TerminalOpener,
    val connections: HostConnections,
    val sessions: SessionDirectory,
    val phone: PhoneActions,
)

/**
 * One open terminal view (pattern: unidirectional state holder). [run] attaches to [place], pumps bytes both ways and
 * attaches again after a broken connection. What the program sends passes the [OutputFilter] before it is drawn. A key
 * is written only while the program's screen is shown; one that is pressed at another time is dropped, never kept for
 * a screen the person has not seen.
 */
class TerminalModel(
    private val place: TerminalPlace,
    private val ports: TerminalPorts,
    newDisplay: (DisplayEvents) -> TerminalDisplay,
) : DisplayEvents {
    private val shown = MutableStateFlow(TerminalUi(trust = firstStepIn(place)))
    private val size = MutableStateFlow<TerminalSize?>(null)
    private val again = Channel<Unit>(Channel.CONFLATED)

    /** Where typed bytes go while the terminal is live. */
    private val keyboard = MutableStateFlow<Channel<Typed>?>(null)

    /** Counts the terminals of this view, so that a prompt of one is never taken for a prompt of the next. */
    private var attachments = 0L

    /** Draws the terminal of this view. */
    val display: TerminalDisplay = newDisplay(this)

    val ui: StateFlow<TerminalUi> = shown.asStateFlow()

    /** What only the person may allow. */
    val questions = TerminalQuestions(shown, ports.phone)

    /** What is typed into the password field. */
    val password = TerminalPassword(shown) { bytes, prompt -> type(Typed(bytes, prompt)) }

    /** The question whether the folder is trusted. */
    val trust = TerminalTrust(shown)

    override fun typed(bytes: ByteArray) = type(Typed(bytes))

    private fun type(typed: Typed) {
        if (typed.isWanted(shown.value)) keyboard.value?.trySend(typed)
    }

    override fun resized(size: TerminalSize) {
        this.size.value = size
    }

    /** The person wants the terminal back: after its end, a refusal, or without a connection. */
    fun attachAgain() {
        again.trySend(Unit)
    }

    /** The person asked to insert the clipboard of the phone. */
    fun paste() {
        ports.phone.clipboardText()?.let(display::paste)
    }

    private fun show(phase: TerminalPhase) = shown.update { it.copy(phase = phase) }

    /** Shows the terminal until the caller is cancelled; that detaches it. */
    suspend fun run() {
        var shownPlace = place
        var phase = attachOnce(shownPlace)
        while (true) {
            if (phase == TerminalPhase.Reconnecting) {
                awaitConnection()
            } else {
                show(phase)
                again.nextTap()
                show(if (phase == NOT_RUNNING) TerminalPhase.Starting else TerminalPhase.Attaching)
            }
            val ready = if (phase == NOT_RUNNING) ports.sessions.started(shownPlace) else Outcome.Success(shownPlace)
            phase = when (ready) {
                is Outcome.Success -> attachOnce(ready.value.also { shownPlace = it })
                is Outcome.Failure -> ready.error
            }
        }
    }

    /** One terminal from its start to its end; returns how it ended. */
    private suspend fun attachOnce(place: TerminalPlace): TerminalPhase {
        val room = size.filterNotNull().first()
        return when (val opened = ports.opener.open(place, room)) {
            is Outcome.Failure -> opened.error.asPhase()

            is Outcome.Success -> try {
                pump(opened.value, room)
                if (opened.value.hasEnded()) {
                    trust.ended(opened.value)
                    TerminalPhase.Ended
                } else {
                    TerminalPhase.Reconnecting
                }
            } finally {
                withContext(NonCancellable) { opened.value.close() }
            }
        }
    }

    private suspend fun pump(terminal: PlaceTerminal, openedWith: TerminalSize) = coroutineScope {
        val attachment = ++attachments
        val typed = Channel<Typed>(Channel.UNLIMITED)
        val writer = launch { for (next in typed) if (next.isWanted(shown.value)) terminal.write(next.bytes) }
        val watch = TrustWatch(terminal, openedWith, trust::saw)
        val sizes = launch { follow(terminal, watch) }
        val filter = OutputFilter(questions::copyRequested)
        display.draw(SOFT_RESET.encodeToByteArray())
        try {
            terminal.output.collect { bytes ->
                val safe = filter.filter(bytes)
                // First of all, so that no password goes out for a question this output has already ended.
                shown.update { it.asked(filter.passwordPrompt?.let { line -> PasswordPrompt(attachment, line) }) }
                watch.drew(safe)
                display.draw(safe)
                if (watch.isShown) keyboard.value = typed
                show(TerminalPhase.Live)
            }
        } finally {
            keyboard.value = null
            shown.update { it.asked(null) }
            writer.cancel()
            sizes.cancel()
        }
    }

    /** Tells the computer the size of the view once it rests and only when it is another one than before. */
    private suspend fun follow(terminal: PlaceTerminal, watch: TrustWatch) {
        size.filterNotNull().collectLatest { wanted ->
            delay(RESIZE_QUIET)
            if (wanted != watch.size) {
                watch.size = wanted
                terminal.resize(wanted)
            }
        }
    }

    /** Waits until opening makes sense again. Without automatic tries it is the person who starts one. */
    private suspend fun awaitConnection() {
        show(TerminalPhase.Reconnecting)
        delay(REOPEN_PAUSE)
        coroutineScope {
            val retries = launch {
                while (true) {
                    again.receive()
                    ports.connections.retry(place.computerId)
                }
            }
            ports.connections.states().map { it[place.computerId] }.first { state ->
                show(if (state is ConnectionState.Offline) TerminalPhase.Offline else TerminalPhase.Reconnecting)
                state.canOpen()
            }
            retries.cancel()
        }
    }
}

/** Bytes on their way to the program; a password [answers] one prompt and no other. */
private class Typed(val bytes: ByteArray, val answers: PasswordPrompt? = null) {
    /**
     * Checked when it is typed and again when it is written, because it may have to wait for the keys before it. No key
     * reaches the question for trust while the app still explains it, and a password only its own question.
     */
    fun isWanted(now: TerminalUi): Boolean =
        now.trust != TrustStep.Explain && (answers == null || now.endsWith(answers))
}

/** A terminal in a folder is opened for the question whether the folder is trusted, and for nothing else. */
private fun firstStepIn(place: TerminalPlace): TrustStep? =
    if (place is TerminalPlace.Folder) TrustStep.Expected else null

/** Waits for a tap; one from before this call was meant for something else. */
private suspend fun Channel<Unit>.nextTap() {
    tryReceive()
    receive()
}

/**
 * Starts the session of [place], which the person asked for. Gives the place to attach to, because the session may go
 * on under another id, or why there is none.
 */
private suspend fun SessionDirectory.started(place: TerminalPlace): Outcome<TerminalPlace, TerminalPhase> =
    when (place) {
        is TerminalPlace.Session -> wake(place.session).map(TerminalPlace::Session).mapError(WakeError::asPhase)
        is TerminalPlace.AgentView, is TerminalPlace.Folder -> Outcome.Success(place)
    }

/** Opening dials by itself unless an attempt already runs or automatic tries stopped. */
private fun ConnectionState?.canOpen(): Boolean = when (this) {
    null, ConnectionState.Idle, ConnectionState.Suspended, is ConnectionState.Online -> true
    ConnectionState.Connecting, is ConnectionState.Reconnecting, is ConnectionState.Offline -> false
}

private fun OpenError.asPhase(): TerminalPhase = when (this) {
    OpenError.HeldElsewhere -> TerminalPhase.Refused(TerminalProblem.HeldElsewhere)
    OpenError.NotRunning -> NOT_RUNNING
    is OpenError.Host -> cause.asPhase(TerminalProblem.Failed)
}

private fun WakeError.asPhase(): TerminalPhase = when (this) {
    WakeError.FolderGone -> TerminalPhase.Refused(TerminalProblem.FolderGone)

    WakeError.HeldElsewhere -> TerminalPhase.Refused(TerminalProblem.HeldElsewhere)

    is WakeError.Copied ->
        TerminalPhase.Refused(if (isRemoved) TerminalProblem.CopyRemoved else TerminalProblem.CopyKept)

    is WakeError.Host -> cause.asPhase(TerminalProblem.NotStarted)
}

private fun HostError.asPhase(problem: TerminalProblem): TerminalPhase =
    if (this == HostError.NotConnected) TerminalPhase.Reconnecting else TerminalPhase.Refused(problem)
