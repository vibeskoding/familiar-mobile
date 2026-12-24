package com.vibeskoding.familiar.app.feature

import androidx.annotation.StringRes
import androidx.compose.ui.input.key.Key

/** Where the shortcut is listed in the shortcuts sheet. */
enum class ShortcutGroup(@StringRes val label: Int) {
    Go(R.string.api_shortcuts_go),
    Session(R.string.api_shortcuts_session),
    Editor(R.string.api_shortcuts_editor),
}

/**
 * Every keyboard shortcut of the app (US-126.1); each is pressed with Ctrl. None of them answers an approval card, and
 * none may be added that does (US-126.3, LS-24): a card is answered with Tab and Enter on its own buttons.
 */
enum class AppShortcut(val key: Key, val keyLabel: String, val group: ShortcutGroup, @StringRes val label: Int) {
    NewSession(Key.N, "N", ShortcutGroup.Go, R.string.api_shortcut_new_session),

    /** Search in the list, the command menu in the message box: whichever has the focus takes it. */
    Search(Key.K, "K", ShortcutGroup.Go, R.string.api_shortcut_search),
    QuickOpen(Key.P, "P", ShortcutGroup.Go, R.string.api_shortcut_quick_open),
    PreviousSession(Key.LeftBracket, "[", ShortcutGroup.Go, R.string.api_shortcut_previous_session),
    NextSession(Key.RightBracket, "]", ShortcutGroup.Go, R.string.api_shortcut_next_session),
    Sidebar(Key.B, "B", ShortcutGroup.Go, R.string.api_shortcut_sidebar),
    ShowShortcuts(Key.Slash, "/", ShortcutGroup.Go, R.string.api_shortcut_show),
    Interrupt(Key.Period, ".", ShortcutGroup.Session, R.string.api_shortcut_interrupt),
    Terminal(Key.Grave, "`", ShortcutGroup.Session, R.string.api_shortcut_terminal),
    Files(Key.E, "Shift+E", ShortcutGroup.Session, R.string.api_shortcut_files),
    LargerText(Key.Equals, "=", ShortcutGroup.Session, R.string.api_shortcut_larger_text),
    SmallerText(Key.Minus, "-", ShortcutGroup.Session, R.string.api_shortcut_smaller_text),
    Find(Key.F, "F", ShortcutGroup.Editor, R.string.api_shortcut_find),
    Replace(Key.H, "H", ShortcutGroup.Editor, R.string.api_shortcut_replace),
    Save(Key.S, "S", ShortcutGroup.Editor, R.string.api_shortcut_save),
    ;

    /** Whether the shortcut needs Shift also outside a terminal. */
    val needsShift: Boolean get() = this == Files
}
