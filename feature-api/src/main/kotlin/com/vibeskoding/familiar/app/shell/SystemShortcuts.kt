package com.vibeskoding.familiar.app.shell

import android.content.Context
import android.view.KeyEvent
import android.view.KeyboardShortcutGroup
import android.view.KeyboardShortcutInfo
import androidx.compose.ui.input.key.nativeKeyCode
import com.vibeskoding.familiar.app.feature.AppShortcut
import com.vibeskoding.familiar.app.feature.Shortcuts

/** The shortcuts that work now, for the system's own list (Meta+/, US-126.1); the same ones as in [ShortcutSheet]. */
fun Shortcuts.forSystemHelper(context: Context): List<KeyboardShortcutGroup> =
    bound.groupBy { it.group }.map { (group, members) ->
        KeyboardShortcutGroup(context.getString(group.label), members.map { it.toSystemInfo(context) })
    }

private fun AppShortcut.toSystemInfo(context: Context): KeyboardShortcutInfo {
    val shift = if (needsShift) KeyEvent.META_SHIFT_ON else 0
    return KeyboardShortcutInfo(context.getString(label), key.nativeKeyCode, KeyEvent.META_CTRL_ON or shift)
}
