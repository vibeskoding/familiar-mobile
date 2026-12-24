package com.vibeskoding.familiar.app.ui.terminal

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.presentation.terminal.TerminalTextSize
import com.vibeskoding.familiar.app.terminal.R
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.layout.WidthClass
import com.vibeskoding.familiar.core.terminal.TerminalKey
import com.vibeskoding.familiar.ui.system.component.BackAction
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.IconAction
import com.vibeskoding.familiar.ui.system.component.IconToggle
import com.vibeskoding.familiar.ui.system.component.MenuButton
import com.vibeskoding.familiar.ui.system.component.MenuEntry
import com.vibeskoding.familiar.ui.system.component.PaneBar
import com.vibeskoding.familiar.ui.system.icons.UiAction
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** Where the bar of the terminal leads. */
@Immutable
class TerminalPlaces(
    val onBack: () -> Unit,
    /** Back to the chat of the session; null for a terminal without a session. */
    val onChat: (() -> Unit)?,
    /** The files of the session; null without one. */
    val onFiles: (() -> Unit)?,
)

/** What the menu and the keys of the terminal do. */
@Immutable
class TerminalActions(
    val onKey: (TerminalKey) -> Unit,
    val onCtrl: () -> Unit,
    val onPaste: () -> Unit,
    val onTextSize: (TerminalTextSize) -> Unit,
    /** Attach again, connect, or start the session, after the terminal stopped. */
    val onAgain: () -> Unit,
)

/**
 * The bar above the terminal: at most three icons and one menu at every [width] (US-041.9). On an expanded window it
 * is the header of a pane, with a way to close it instead of the toggles.
 */
@Composable
internal fun TerminalBar(title: String, width: WidthClass, places: TerminalPlaces, menu: List<MenuEntry>) {
    val isPane = width >= WidthClass.Expanded
    PaneBar {
        if (!isPane) BackAction(places.onBack)
        val start = if (isPane) SpacingTokens.padding else SpacingTokens.s1
        FamiliarText(
            text = title,
            modifier = Modifier.weight(1f).padding(start = start.toComposeDp()).semantics { heading() },
            role = TextRole.Row,
            maxLines = 1,
        )
        when (width) {
            WidthClass.Compact -> places.onChat?.let { ChatToggle(it) }

            WidthClass.Medium -> {
                places.onChat?.let { ChatToggle(it) }
                places.onFiles?.let { IconAction(UiAction.Files, stringResource(R.string.terminal_files), it) }
            }

            WidthClass.Expanded, WidthClass.Large ->
                IconAction(UiAction.Close, stringResource(R.string.terminal_close), places.onBack)
        }
        MenuButton(UiAction.MoreActions, stringResource(R.string.terminal_options), menu)
    }
}

/** The Terminal toggle of the session bar, pressed; pressing it again returns to the chat (DEC-71). */
@Composable
private fun ChatToggle(onChat: () -> Unit) =
    IconToggle(UiAction.OpenTerminal, stringResource(R.string.terminal_toggle), pressed = true, onChat)

/** The keys and the text sizes that have no place in the row of extra keys (US-041.9). */
@Composable
internal fun terminalMenu(textSize: TerminalTextSize, actions: TerminalActions): List<MenuEntry> = listOf(
    MenuEntry(UiAction.Paste, stringResource(R.string.terminal_paste), actions.onPaste),
    MenuEntry(
        action = UiAction.PageUp,
        label = stringResource(R.string.terminal_page_up),
        onClick = { actions.onKey(TerminalKey.PageUp) },
    ),
    MenuEntry(
        action = UiAction.PageDown,
        label = stringResource(R.string.terminal_page_down),
        onClick = { actions.onKey(TerminalKey.PageDown) },
    ),
    MenuEntry(
        action = UiAction.LargerText,
        label = stringResource(R.string.terminal_larger_text),
        onClick = { actions.onTextSize(textSize.larger()) },
        enabled = textSize.canGrow,
    ),
    MenuEntry(
        action = UiAction.SmallerText,
        label = stringResource(R.string.terminal_smaller_text),
        onClick = { actions.onTextSize(textSize.smaller()) },
        enabled = textSize.canShrink,
    ),
)
