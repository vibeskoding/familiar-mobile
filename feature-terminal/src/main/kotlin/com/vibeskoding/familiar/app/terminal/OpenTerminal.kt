package com.vibeskoding.familiar.app.terminal

import androidx.lifecycle.ViewModel
import com.vibeskoding.familiar.app.adapter.terminal.DrawnDisplay
import com.vibeskoding.familiar.app.presentation.terminal.TerminalModel
import com.vibeskoding.familiar.app.presentation.terminal.TerminalPorts
import com.vibeskoding.familiar.host.terminal.DisplayEvents
import com.vibeskoding.familiar.host.terminal.TerminalPlace
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch

/**
 * The open terminal of one place. The shell keeps it while the place is in its stack, so a rotation, a fold or a screen
 * on top of it neither detaches it nor loses its scrollback, and clears it when the person leaves for good. It runs in
 * [scope], which outlives it, so that the detach always finishes.
 */
internal class OpenTerminal(
    place: TerminalPlace,
    ports: TerminalPorts,
    private val scope: CoroutineScope,
    newDisplay: (DisplayEvents) -> DrawnDisplay,
) : ViewModel() {
    val model: TerminalModel
    val display: DrawnDisplay
    private val running: Job

    init {
        lateinit var drawn: DrawnDisplay
        model = TerminalModel(place, ports) { events -> newDisplay(events).also { drawn = it } }
        display = drawn
        running = scope.launch { model.run() }
    }

    /** Detaches, then frees the display, on the main thread because the view may still draw this frame. */
    override fun onCleared() {
        scope.launch(Dispatchers.Main) {
            running.cancelAndJoin()
            display.close()
        }
    }
}
