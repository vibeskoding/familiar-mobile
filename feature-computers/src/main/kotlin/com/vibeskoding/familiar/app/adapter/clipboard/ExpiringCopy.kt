package com.vibeskoding.familiar.app.adapter.clipboard

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

/** How long a copied key stays on the clipboard (US-003.5). */
internal val COPY_LIFETIME = 60.seconds

/** The clipboard of the phone, as far as an expiring copy needs it. */
internal interface PhoneClipboard {
    fun put(text: String)

    /** Whether it still holds [text], or null while the app may not read it: Android hides it from the background. */
    fun holds(text: String): Boolean?

    fun clear()
}

/** The clipboard of Android. A copy is marked as sensitive, so no preview of it is shown. */
internal class AndroidClipboard(private val label: () -> String, private val context: () -> Context) : PhoneClipboard {
    private val manager get() = context().getSystemService(ClipboardManager::class.java)

    override fun put(text: String) {
        val clip = ClipData.newPlainText(label(), text)
        clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
        manager.setPrimaryClip(clip)
    }

    override fun holds(text: String): Boolean? =
        manager.primaryClip?.let { it.itemCount > 0 && it.getItemAt(0).text?.toString() == text }

    override fun clear() = manager.clearPrimaryClip()
}

/**
 * Copies a text and takes it off the clipboard again after [COPY_LIFETIME], but only while the clipboard provably
 * still holds it: what the person copied since is never cleared. When Android does not let the app look, it looks again
 * as soon as the app is in front ([settle]).
 */
internal class ExpiringCopy(private val clipboard: PhoneClipboard, private val scope: CoroutineScope) {
    private var pending: String? = null
    private var isDue = false
    private var timer: Job? = null

    @Synchronized
    fun copy(text: String) {
        timer?.cancel()
        clipboard.put(text)
        pending = text
        isDue = false
        timer = scope.launch {
            delay(COPY_LIFETIME)
            expire()
        }
    }

    /** Clears an expired copy if it is still there; called when the app is in front again. */
    @Synchronized
    fun settle() {
        val text = pending?.takeIf { isDue } ?: return
        when (clipboard.holds(text)) {
            true -> {
                clipboard.clear()
                pending = null
            }

            false -> pending = null

            null -> Unit
        }
    }

    @Synchronized
    private fun expire() {
        isDue = true
        settle()
    }
}
