package com.vibeskoding.familiar.app.adapter.terminal

import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.sp
import com.vibeskoding.familiar.core.design.Argb
import com.vibeskoding.familiar.core.design.Sp
import com.vibeskoding.familiar.core.design.TerminalColours
import com.vibeskoding.familiar.core.terminal.KeyChord
import com.vibeskoding.familiar.core.terminal.KeyRoute
import com.vibeskoding.familiar.core.terminal.TerminalKey
import com.vibeskoding.familiar.core.terminal.TerminalShortcut
import com.vibeskoding.familiar.core.terminal.routeOf
import com.vibeskoding.familiar.core.terminal.terminalSafe
import com.vibeskoding.familiar.host.terminal.DisplayEvents
import com.vibeskoding.familiar.host.terminal.TerminalDisplay
import com.vibeskoding.familiar.host.terminal.TerminalSize
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.connectbot.terminal.ModifierManager
import org.connectbot.terminal.SelectionController
import org.connectbot.terminal.Terminal
import org.connectbot.terminal.TerminalEmulator
import org.connectbot.terminal.TerminalEmulatorFactory
import org.connectbot.terminal.VTermKey
import android.view.KeyEvent as AndroidKeyEvent

/** Modifier bits of libvterm. */
private const val SHIFT = 1
private const val CONTROL = 4

/** What the terminal looks like. */
data class EmulatorLook(val colours: TerminalColours, val textSize: Sp)

/** What the person does on the terminal that is not typing. */
class EmulatorEvents(val onShortcut: (TerminalShortcut) -> Unit, val onLink: (String) -> Unit, val onPaste: () -> Unit)

/** A [TerminalDisplay] with a view of its own. */
interface DrawnDisplay : TerminalDisplay {
    /** The terminal itself; it takes the focus and shows the soft keyboard, without suggestions. */
    @Composable
    fun Content(look: EmulatorLook, events: EmulatorEvents, modifier: Modifier)

    /** Gives the focus back to the terminal, which must be on the screen. */
    fun takeFocus()
}

/**
 * The terminal drawn by termlib (native code). The output filter in front of it drops every query, so it has nothing
 * to reply to: every byte it hands out is a key, or text, of the person.
 */
class EmulatorDisplay(events: DisplayEvents) : DrawnDisplay {
    private val ctrl = MutableStateFlow(false)
    private val focus = FocusRequester()
    private var selection: SelectionController? = null

    private val emulator: TerminalEmulator = TerminalEmulatorFactory.create(
        looper = Looper.getMainLooper(),
        onKeyboardInput = events::typed,
        onResize = { events.resized(TerminalSize(it.columns, it.rows)) },
    )

    /** Ctrl of the extra keys, for the next key of any keyboard. */
    private val held = object : ModifierManager {
        override fun isCtrlActive(): Boolean = ctrl.value

        override fun isAltActive(): Boolean = false

        override fun isShiftActive(): Boolean = false

        override fun clearTransients() {
            ctrl.value = false
        }
    }

    override val isCtrlHeld: StateFlow<Boolean> = ctrl.asStateFlow()

    override fun draw(bytes: ByteArray) {
        if (bytes.isNotEmpty()) emulator.writeInput(bytes)
    }

    override fun press(key: TerminalKey) {
        val shift = if (key == TerminalKey.BackTab) SHIFT else 0
        val control = if (ctrl.value) CONTROL else 0
        emulator.dispatchKey(shift or control, key.code())
        held.clearTransients()
    }

    override fun toggleCtrl() {
        ctrl.value = !ctrl.value
    }

    override fun paste(text: String) {
        val clean = terminalSafe(text)
        if (clean.isNotEmpty()) emulator.pasteText(clean)
    }

    override fun copySelection() {
        selection?.takeIf { it.isSelectionActive }?.copySelection()
    }

    override fun close() = emulator.close()

    override fun takeFocus() {
        focus.requestFocus()
    }

    @Composable
    override fun Content(look: EmulatorLook, events: EmulatorEvents, modifier: Modifier) {
        val colours = look.colours
        val background = colours.background.toColour()
        LaunchedEffect(colours) {
            val ansi = IntArray(colours.ansi.size) { colours.ansi[it].value.toInt() }
            emulator.applyColorScheme(ansi, colours.foreground.value.toInt(), colours.background.value.toInt())
        }
        Terminal(
            terminalEmulator = emulator,
            modifier = modifier.background(background),
            initialFontSize = look.textSize.value.sp,
            backgroundColor = background,
            foregroundColor = colours.foreground.toColour(),
            keyboardEnabled = true,
            focusRequester = focus,
            modifierManager = held,
            onSelectionControllerAvailable = { selection = it },
            onHyperlinkClick = events.onLink,
            onPasteRequest = events.onPaste,
            onInterceptKey = { event -> keepsForApp(event, events.onShortcut) },
        )
    }
}

private fun Argb.toColour() = Color(value.toInt())

/** Runs the shortcut of [event], if it is one of the app; true when the key must not be typed. */
internal fun keepsForApp(event: KeyEvent, onShortcut: (TerminalShortcut) -> Unit): Boolean {
    if (AndroidKeyEvent.isModifierKey(event.nativeKeyEvent.keyCode)) return false
    return when (val route = routeOf(event.chord())) {
        KeyRoute.Program -> false

        is KeyRoute.App -> {
            if (event.type == KeyEventType.KeyDown) route.shortcut?.let(onShortcut)
            true
        }
    }
}

private fun KeyEvent.chord() = KeyChord(
    symbol = nativeKeyEvent.getUnicodeChar(0).takeIf { it > 0 }?.toChar(),
    isCtrl = isCtrlPressed,
    isShift = isShiftPressed,
    isAlt = isAltPressed,
)

private fun TerminalKey.code(): Int = when (this) {
    TerminalKey.Escape -> VTermKey.ESCAPE
    TerminalKey.Tab, TerminalKey.BackTab -> VTermKey.TAB
    TerminalKey.Up -> VTermKey.UP
    TerminalKey.Down -> VTermKey.DOWN
    TerminalKey.Left -> VTermKey.LEFT
    TerminalKey.Right -> VTermKey.RIGHT
    TerminalKey.PageUp -> VTermKey.PAGEUP
    TerminalKey.PageDown -> VTermKey.PAGEDOWN
}
