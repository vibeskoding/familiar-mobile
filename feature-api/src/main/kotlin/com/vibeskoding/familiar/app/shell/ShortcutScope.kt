package com.vibeskoding.familiar.app.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.onPreviewKeyEvent
import com.vibeskoding.familiar.app.feature.LocalShortcuts
import com.vibeskoding.familiar.app.feature.Shortcuts

/** Gives [content] its [shortcuts] and lets them see a key before whatever has the focus. */
@Composable
internal fun ShortcutScope(shortcuts: Shortcuts, content: @Composable BoxScope.() -> Unit) {
    CompositionLocalProvider(LocalShortcuts provides shortcuts) {
        Box(Modifier.fillMaxSize().onPreviewKeyEvent(shortcuts::handle), content = content)
    }
}
