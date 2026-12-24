package com.vibeskoding.familiar.app.ui.approvals

import android.content.ClipData
import android.content.ClipDescription
import android.os.PersistableBundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.toClipEntry
import kotlinx.coroutines.launch

/**
 * Puts a text of a request on the clipboard, marked as sensitive so that the system shows no preview of it (US-072.3):
 * a command or a file text can hold a secret. The system itself says that something was copied.
 */
@Composable
internal fun rememberSensitiveCopy(): (String) -> Unit {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    return { text -> scope.launch { clipboard.setClipEntry(sensitive(text).toClipEntry()) } }
}

private fun sensitive(text: String): ClipData = ClipData.newPlainText(null, text).apply {
    description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
}
