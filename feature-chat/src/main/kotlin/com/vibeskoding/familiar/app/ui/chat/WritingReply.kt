package com.vibeskoding.familiar.app.ui.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.vibeskoding.familiar.ui.system.render.PlainText

/**
 * The [lines] of the reply that is being written, as the screen of the computer shows them: plain, since a line is not
 * formatted before the reply is complete (US-222). They come from the computer, so hidden characters show. O(length).
 */
@Composable
internal fun WritingReply(lines: List<String>) {
    if (lines.isEmpty()) return
    Box(Modifier.fillMaxWidth()) { PlainText(lines.joinToString("\n")) }
}
