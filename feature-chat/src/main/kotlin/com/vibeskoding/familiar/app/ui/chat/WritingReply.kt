package com.vibeskoding.familiar.app.ui.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.vibeskoding.familiar.ui.system.render.PlainText

private const val LINES_IN_ONE_TEXT = 500

/**
 * The [lines] of the reply that is being written, as the screen of the computer shows them: plain, since a line is not
 * formatted before the reply is complete (US-222). They come from the computer, so hidden characters show. O(length).
 */
@Composable
internal fun WritingReply(lines: List<String>) {
    if (lines.isEmpty()) return
    Column(Modifier.fillMaxWidth()) {
        // A part that did not change is not laid out again, so a long reply grows in linear time (US-222.3).
        lines.chunked(LINES_IN_ONE_TEXT).forEach { PlainText(it.joinToString("\n")) }
    }
}
