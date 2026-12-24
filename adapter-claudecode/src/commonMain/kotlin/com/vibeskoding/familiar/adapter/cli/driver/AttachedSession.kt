package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.core.driver.SessionMode
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.terminal.ScreenEmulator
import com.vibeskoding.familiar.core.terminal.TerminalScreen
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.terminal.TerminalChannel
import com.vibeskoding.familiar.host.terminal.TerminalSize
import com.vibeskoding.familiar.host.terminal.TypeError
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** Ends a drive with [error]. It stays inside this package: [DrivenTerminal] turns it into a typed result. */
internal class DriveStop(val error: TypeError, cause: Throwable? = null) : Exception(cause)

internal fun stop(error: TypeError, cause: Throwable? = null): Nothing = throw DriveStop(error, cause)

/** The keys the driver may press. A key that ends or detaches a session has no entry, so it cannot be sent. */
internal enum class DriverKey(val bytes: String) {
    Escape("\u001B"),
    ClearLine("\u0015"),
    Submit("\r"),
    NextMode("\u001B[Z"),
    Up("\u001B[A"),
}

/** Longest wait for the first frame: starting the CLI on a busy computer takes a few seconds. */
private val FIRST_FRAME_LIMIT = 10.seconds

/** Longest wait for the message box once something is drawn; a dialog in its place stays. */
private val PROMPT_LIMIT = 2.seconds

/** A screen must still be the same after this pause: the CLI loses keys that come before its first frame is done. */
private val SETTLE = 100.milliseconds

/** Longest wait for a frame that has begun to be complete. */
private val FRAME_LIMIT = 2.seconds

private enum class FramePhase { Whole, Drawing, Ended }

/** The last whole [screen]; while the next one is [FramePhase.Drawing], what it will show is not known yet. */
private class Frame(val screen: TerminalScreen?, val phase: FramePhase) {
    val isEnded: Boolean get() = phase == FramePhase.Ended
}

/** One attached session: reads its screen and presses keys on a screen that was just seen. */
internal class AttachedSession(private val channel: TerminalChannel, size: TerminalSize) {
    private val emulator = ScreenEmulator(size.columns, size.rows)
    private val frames = MutableStateFlow(Frame(screen = null, FramePhase.Whole))

    /** Draws the output until the computer ends it. */
    suspend fun read() {
        try {
            channel.output.collect { bytes ->
                emulator.feed(bytes)
                frames.value = if (emulator.isDrawing) {
                    Frame(frames.value.screen, FramePhase.Drawing)
                } else {
                    Frame(emulator.screen(), FramePhase.Whole)
                }
            }
        } finally {
            frames.value = Frame(frames.value.screen, FramePhase.Ended)
        }
    }

    /**
     * What [match] finds on the screen now, or null; never from a session that has ended. A frame that is being drawn
     * may hold a dialog, so its end is awaited first; the drive stops when it does not end.
     */
    suspend fun <T : Any> now(match: (TerminalScreen) -> T?): T? {
        val frame = withTimeoutOrNull(FRAME_LIMIT) { frames.first { it.phase != FramePhase.Drawing } }
        return found(frame ?: stop(TypeError.NotAtPrompt), match)
    }

    /** The mode the last whole frame shows, or null when it shows none or another one is being drawn. */
    fun shownMode(): SessionMode? = frames.value.takeIf { it.phase != FramePhase.Drawing }
        ?.screen?.let(::promptScreenOf)?.mode

    private fun <T : Any> found(frame: Frame, match: (TerminalScreen) -> T?): T? =
        frame.screen?.takeUnless { frame.isEnded }?.let(match)

    /** The first thing [match] finds within [limit], or null. A lost session stops the drive. */
    suspend fun <T : Any> await(limit: Duration, match: (TerminalScreen) -> T?): T? {
        val frame = withTimeoutOrNull(limit) { frames.first { it.isEnded || found(it, match) != null } } ?: return null
        return found(frame, match) ?: stop(TypeError.Host(HostError.NotConnected))
    }

    /** The message box, seen twice; stops the drive when there is none, because a key could then answer a dialog. */
    suspend fun prompt(): PromptScreen {
        await(FIRST_FRAME_LIMIT) { screen -> screen.takeIf { shown -> shown.rows.any { it.text.isNotEmpty() } } }
            ?: stop(TypeError.Host(HostError.TimedOut))
        await(PROMPT_LIMIT, ::promptScreenOf) ?: stop(TypeError.NotAtPrompt)
        delay(SETTLE)
        return now(::promptScreenOf) ?: stop(TypeError.NotAtPrompt)
    }

    /** Presses [key] when [isExpected] holds for the whole screen now; else it stops the drive and sends nothing. */
    suspend fun press(key: DriverKey, isExpected: (TerminalScreen) -> Boolean) {
        if (!pressIf(key, isExpected)) stop(TypeError.NotAtPrompt)
    }

    /** Presses [key] and is true, or is false and sends nothing when [isExpected] does not hold for the screen now. */
    suspend fun pressIf(key: DriverKey, isExpected: (TerminalScreen) -> Boolean): Boolean =
        pressIf(key.bytes, isExpected)

    /** Presses the number of a choice, which the caller has read from the screen that [isExpected] checks. */
    suspend fun choose(number: Char, isExpected: (TerminalScreen) -> Boolean) {
        if (!pressIf(number.toString(), isExpected)) stop(TypeError.NotAtPrompt)
    }

    private suspend fun pressIf(bytes: String, isExpected: (TerminalScreen) -> Boolean): Boolean {
        val isShown = now { screen -> isExpected(screen).takeIf { it } } != null
        if (isShown) write(bytes)
        return isShown
    }

    /** Writes [text] as it is; only a piece of a cleaned paste may come here. */
    suspend fun write(text: String) {
        when (val written = channel.write(text.encodeToByteArray())) {
            is Outcome.Success -> Unit
            is Outcome.Failure -> stop(TypeError.Host(written.error))
        }
    }
}
