package com.vibeskoding.familiar.app.presentation.terminal

import com.vibeskoding.familiar.core.terminal.ScreenEmulator
import com.vibeskoding.familiar.host.terminal.FolderTrust
import com.vibeskoding.familiar.host.terminal.PlaceTerminal
import com.vibeskoding.familiar.host.terminal.TerminalSize
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** The way through the question whether the folder is trusted (US-043; pattern: finite state machine). */
class TerminalTrust internal constructor(private val shown: MutableStateFlow<TerminalUi>) {
    /** A program that took messages once in this view works in its folder: what it asks later is something else. */
    private var hasSettled = false

    /** The person read what it is about and wants to answer in the terminal. */
    fun answer() = move { if (it == TrustStep.Explain) TrustStep.Answer else it }

    /** The view went on after the answer. */
    fun finished() = move { null }

    internal fun saw(trust: FolderTrust) {
        move { step ->
            when (trust) {
                FolderTrust.Unknown -> step

                FolderTrust.Asked ->
                    step?.takeIf { it != TrustStep.Expected } ?: TrustStep.Explain.takeIf { !hasSettled }

                FolderTrust.Settled -> step?.let { TrustStep.Accepted }
            }
        }
        hasSettled = hasSettled || trust == FolderTrust.Settled
    }

    /** The program of [terminal] ended. Without a question that was asked, that says nothing about trust. */
    internal suspend fun ended(terminal: PlaceTerminal) {
        if (shown.value.trust in setOf(null, TrustStep.Expected)) return
        val isOver = terminal.isSessionOver()
        move { step -> step?.takeIf { isOver }?.let { TrustStep.Declined } }
    }

    private fun move(next: (TrustStep?) -> TrustStep?) = shown.update { it.copy(trust = next(it.trust)) }
}

/**
 * Reads the output of [terminal] on a screen of its own until the program takes messages; after that it costs nothing.
 * It also says when the program's screen is shown, so that keys may go. One collector calls [drew]; [size] may change
 * on another thread.
 */
internal class TrustWatch(
    private val terminal: PlaceTerminal,
    @Volatile var size: TerminalSize,
    private val onTrust: (FolderTrust) -> Unit,
) {
    private var drawnAt = size
    private var screen = ScreenEmulator(size.columns, size.rows)
    private var isSettled = false

    /** True from the first complete frame with the program's screen on; what it asks is classified by then. */
    var isShown = false
        private set

    /** O(bytes), and O(cells) for each complete frame until the program takes messages. */
    fun drew(output: ByteArray) {
        if (isSettled) return
        val now = size
        if (now != drawnAt) {
            drawnAt = now
            screen = ScreenEmulator(now.columns, now.rows)
        }
        screen.feed(output)
        if (screen.isDrawing) return
        val drawn = screen.screen()
        val trust = terminal.folderTrust(drawn)
        isSettled = trust == FolderTrust.Settled
        onTrust(trust)
        isShown = isShown || isSettled || terminal.showsProgram(drawn)
    }
}
