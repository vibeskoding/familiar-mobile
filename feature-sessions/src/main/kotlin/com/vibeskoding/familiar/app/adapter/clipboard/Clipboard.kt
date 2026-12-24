package com.vibeskoding.familiar.app.adapter.clipboard

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

/** How long a sensitive text stays on the clipboard. */
private val SENSITIVE_LIFETIME = 60.seconds

/** Marks a clip as ours, so that a later clip of another app is never cleared. */
private const val SENSITIVE_LABEL = "familiar-sensitive"

/** Puts texts on the clipboard. The system shows its own confirmation (Android 13 and later). */
internal class Clipboard(context: Context, private val scope: CoroutineScope) {
    private val manager = context.getSystemService(ClipboardManager::class.java)

    fun copy(text: String) = manager.setPrimaryClip(ClipData.newPlainText(null, text))

    /**
     * Copies [text] hidden from previews and clears it after [SENSITIVE_LIFETIME], unless another text took its place.
     * Android lets only the app in front look at the clipboard, so in the background the clip stays until the system
     * clears it.
     */
    fun copySensitive(text: String) {
        val clip = ClipData.newPlainText(SENSITIVE_LABEL, text)
        clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
        manager.setPrimaryClip(clip)
        scope.launch {
            delay(SENSITIVE_LIFETIME)
            if (manager.primaryClipDescription?.label == SENSITIVE_LABEL) manager.clearPrimaryClip()
        }
    }
}
