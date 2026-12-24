package com.vibeskoding.familiar.app.terminal

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.vibeskoding.familiar.app.adapter.terminal.DrawnDisplay
import com.vibeskoding.familiar.app.adapter.terminal.EmulatorEvents
import com.vibeskoding.familiar.app.adapter.terminal.EmulatorLook
import com.vibeskoding.familiar.core.terminal.ScreenEmulator
import com.vibeskoding.familiar.core.terminal.TerminalKey
import com.vibeskoding.familiar.host.terminal.DisplayEvents
import com.vibeskoding.familiar.host.terminal.TerminalSize
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * A display without native code, which does not load on the JVM of the tests: it draws with our own screen reader and
 * types a key as its name. [size] is reported as soon as it is made, like a view that was laid out.
 */
internal class ScreenDisplay(val events: DisplayEvents, size: TerminalSize = TerminalSize(80, 24)) : DrawnDisplay {
    private val emulator = ScreenEmulator(size.columns, size.rows)
    private val drawn = MutableStateFlow("")
    private val ctrl = MutableStateFlow(false)

    /** The text on the screen. */
    val text: StateFlow<String> = drawn

    /** Everything it was given to draw, as it came. */
    val given = StringBuffer()
    val pasted = mutableListOf<String>()

    /** How often it was given the focus back. */
    var focused = 0
    var lastEvents: EmulatorEvents? = null
    var lastLook: EmulatorLook? = null

    @Volatile
    var isClosed = false
        private set

    init {
        events.resized(size)
    }

    override val isCtrlHeld: StateFlow<Boolean> = ctrl

    override fun draw(bytes: ByteArray) {
        check(!isClosed) { "drawn on after it was closed" }
        given.append(bytes.decodeToString())
        emulator.feed(bytes)
        drawn.value = emulator.screen().rows.joinToString("\n") { it.text }.trimEnd()
    }

    override fun press(key: TerminalKey) {
        events.typed((if (ctrl.value) "<Ctrl-$key>" else "<$key>").encodeToByteArray())
        ctrl.value = false
    }

    override fun toggleCtrl() {
        ctrl.value = !ctrl.value
    }

    override fun paste(text: String) {
        pasted += text
    }

    override fun copySelection() = Unit

    override fun takeFocus() {
        focused++
    }

    override fun close() {
        isClosed = true
    }

    @Composable
    override fun Content(look: EmulatorLook, events: EmulatorEvents, modifier: Modifier) {
        lastEvents = events
        lastLook = look
        val shown by text.collectAsState()
        BasicText(shown, modifier)
    }
}
