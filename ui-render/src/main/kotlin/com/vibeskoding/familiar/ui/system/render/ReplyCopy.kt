package com.vibeskoding.familiar.ui.system.render

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource

/** The copies of a whole reply, whose Markdown is [source] (US-230.2). */
@Composable
fun ReplyCopies(source: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), Arrangement.End) {
        CopiesOfText(stringResource(R.string.render_copy_reply), source) { NativeMarkdown.parse(source) }
    }
}
