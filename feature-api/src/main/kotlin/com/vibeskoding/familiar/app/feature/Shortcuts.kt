package com.vibeskoding.familiar.app.feature

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type

/**
 * Finds the action of a pressed shortcut (pattern: chain of responsibility). Whoever is on the screen registers what a
 * shortcut does there; the newest one wins, so a pane that opened last answers first.
 */
@Stable
class Shortcuts {
    private val actions = mutableMapOf<AppShortcut, List<() -> Unit>>()

    /** Set while a terminal has the focus: then every key that is not Ctrl+Shift+key belongs to the program in it. */
    internal var isTerminalFocused = false

    /** The shortcuts that do something on the screen as it is now, in the order of the list. */
    val bound: List<AppShortcut> get() = AppShortcut.entries.filter { actions[it].orEmpty().isNotEmpty() }

    /** Runs the action of [event]; false leaves the key to whatever has the focus. */
    fun handle(event: KeyEvent): Boolean {
        val shortcut = if (event.type == KeyEventType.KeyDown) shortcutOf(event) else null
        val action = actions[shortcut]?.lastOrNull()
        action?.invoke()
        return action != null
    }

    internal fun add(shortcut: AppShortcut, action: () -> Unit) {
        actions[shortcut] = actions[shortcut].orEmpty() + action
    }

    internal fun remove(shortcut: AppShortcut, action: () -> Unit) {
        actions[shortcut] = actions[shortcut].orEmpty() - action
    }

    private fun shortcutOf(event: KeyEvent): AppShortcut? {
        if (!event.isCtrlPressed || event.isAltPressed || event.isMetaPressed) return null
        return AppShortcut.entries.firstOrNull { shortcut ->
            shortcut.key == event.key && event.isShiftPressed == (shortcut.needsShift || isTerminalFocused)
        }
    }
}

/** The shortcuts of the window; the shell provides them. */
val LocalShortcuts = staticCompositionLocalOf { Shortcuts() }

/** While this is on the screen and [enabled], [shortcut] runs [action]. */
@Composable
fun OnShortcut(shortcut: AppShortcut, enabled: Boolean = true, action: () -> Unit) {
    val shortcuts = LocalShortcuts.current
    val latest by rememberUpdatedState(action)
    DisposableEffect(shortcuts, shortcut, enabled) {
        val run = { latest() }
        if (enabled) shortcuts.add(shortcut, run)
        onDispose { shortcuts.remove(shortcut, run) }
    }
}

/** Marks the terminal: while it has the focus only Ctrl+Shift+key stays with the app (US-126.4, US-041.7). */
@Composable
fun Modifier.keepsKeysForTheProgram(): Modifier {
    val shortcuts = LocalShortcuts.current
    DisposableEffect(shortcuts) { onDispose { shortcuts.isTerminalFocused = false } }
    return onFocusChanged { shortcuts.isTerminalFocused = it.hasFocus }
}
