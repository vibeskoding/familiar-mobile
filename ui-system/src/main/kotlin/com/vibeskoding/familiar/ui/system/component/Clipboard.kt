package com.vibeskoding.familiar.ui.system.component

import android.content.ClipData
import android.content.ClipDescription
import android.os.PersistableBundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.toClipEntry
import kotlinx.coroutines.launch

/** Puts a text on the clipboard of the phone. The system itself says that something was copied. */
@Composable
fun rememberCopy(): (String) -> Unit = rememberClip { ClipData.newPlainText(null, it) }

/**
 * Like [rememberCopy], for a text that can hold a secret, such as a command or the text of a file: the clip is marked
 * as sensitive, so the system shows no preview of it (US-072.3).
 */
@Composable
fun rememberSensitiveCopy(): (String) -> Unit = rememberClip { sensitiveClip(it) }

@Composable
private fun rememberClip(clipOf: (String) -> ClipData): (String) -> Unit {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    return remember(clipboard, scope) {
        { text -> scope.launch { clipboard.setClipEntry(clipOf(text).toClipEntry()) } }
    }
}

private fun sensitiveClip(text: String): ClipData = ClipData.newPlainText(null, text).apply {
    description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
}
