package com.vibeskoding.familiar.app.ui.terminal

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.terminal.R
import com.vibeskoding.familiar.core.design.ControlTokens
import com.vibeskoding.familiar.core.terminal.TerminalKey
import com.vibeskoding.familiar.core.terminal.TerminalTokens
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** A key of the row: what stands on it and what a screen reader says. */
private class ExtraKey(val key: TerminalKey, @StringRes val label: Int, @StringRes val spoken: Int)

private val BEFORE_CTRL = listOf(
    ExtraKey(TerminalKey.Escape, R.string.terminal_key_escape, R.string.terminal_say_escape),
    ExtraKey(TerminalKey.Tab, R.string.terminal_key_tab, R.string.terminal_say_tab),
    ExtraKey(TerminalKey.BackTab, R.string.terminal_key_back_tab, R.string.terminal_say_back_tab),
)
private val AFTER_CTRL = listOf(
    ExtraKey(TerminalKey.Up, R.string.terminal_key_up, R.string.terminal_say_up),
    ExtraKey(TerminalKey.Down, R.string.terminal_key_down, R.string.terminal_say_down),
    ExtraKey(TerminalKey.Left, R.string.terminal_key_left, R.string.terminal_say_left),
    ExtraKey(TerminalKey.Right, R.string.terminal_key_right, R.string.terminal_say_right),
)

/**
 * The eight keys a phone keyboard lacks, in one row that never scrolls (US-041.1). They are as high to touch as every
 * other control but only [TerminalTokens.keyRow] high to see; the rest of the touch area lies over the end of the
 * terminal. A tap leaves the focus in the terminal.
 */
@Composable
internal fun ExtraKeys(
    isCtrlHeld: Boolean,
    onKey: (TerminalKey) -> Unit,
    onCtrl: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth().height(ControlTokens.hitTouch.toComposeDp()).focusProperties { canFocus = false }) {
        BEFORE_CTRL.forEach { Key(it, onKey) }
        CtrlKey(isCtrlHeld, onCtrl)
        AFTER_CTRL.forEach { Key(it, onKey) }
    }
}

@Composable
private fun RowScope.Key(key: ExtraKey, onKey: (TerminalKey) -> Unit) {
    val touch = remember { MutableInteractionSource() }
    val isPressed by touch.collectIsPressedAsState()
    KeyCap(
        label = stringResource(key.label),
        spoken = stringResource(key.spoken),
        isLit = isPressed,
        modifier = Modifier.clickable(touch, indication = null, role = Role.Button) { onKey(key.key) },
    )
}

@Composable
private fun RowScope.CtrlKey(isHeld: Boolean, onToggle: () -> Unit) {
    val touch = remember { MutableInteractionSource() }
    KeyCap(
        label = stringResource(R.string.terminal_key_ctrl),
        spoken = stringResource(R.string.terminal_say_ctrl),
        isLit = isHeld,
        modifier = Modifier.toggleable(isHeld, touch, indication = null, role = Role.Switch) { onToggle() },
    )
}

@Composable
private fun RowScope.KeyCap(label: String, spoken: String, isLit: Boolean, modifier: Modifier) {
    val palette = FamiliarTheme.palette
    val fill = if (isLit) palette.accent.accent else palette.surface.surface
    Box(
        modifier = Modifier.weight(1f).fillMaxHeight().then(modifier).semantics { contentDescription = spoken },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(TerminalTokens.keyRow.toComposeDp())
                .background(fill.toColor())
                .clearAndSetSemantics { },
            contentAlignment = Alignment.Center,
        ) {
            val colour = if (isLit) palette.accent.onAccent else palette.surface.foreground
            FamiliarText(label, role = TextRole.Meta, colour = colour, maxLines = 1)
        }
    }
}
