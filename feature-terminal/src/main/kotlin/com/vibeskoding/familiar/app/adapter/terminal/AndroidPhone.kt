package com.vibeskoding.familiar.app.adapter.terminal

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import com.vibeskoding.familiar.core.terminal.isSafeLink

/** The clipboard and the browser of the phone. Each call returns whether it worked. */
class AndroidPhone(private val context: Context) {
    private val clipboard: ClipboardManager? get() = context.getSystemService(ClipboardManager::class.java)

    /** The text on the clipboard; Android shows its own notice when it is read. */
    fun clipboardText(): String? = clipboard?.primaryClip
        ?.takeIf { it.itemCount > 0 }
        ?.getItemAt(0)
        ?.coerceToText(context)
        ?.toString()
        ?.takeIf { it.isNotEmpty() }

    @Suppress("SwallowedException") // reason: the caller tells the person; the text must not reach a log
    fun copy(text: String): Boolean = try {
        clipboard?.setPrimaryClip(ClipData.newPlainText(null, text)) != null
    } catch (_: RuntimeException) {
        // The clipboard service throws this for a text over the size of one system message (about 1 MB).
        false
    }

    @Suppress("SwallowedException") // reason: the caller tells the person that no browser is installed
    fun open(address: String): Boolean {
        if (!isSafeLink(address)) return false
        val view = Intent(Intent.ACTION_VIEW, address.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(view)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }
}
