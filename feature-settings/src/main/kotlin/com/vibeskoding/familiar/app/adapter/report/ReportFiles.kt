package com.vibeskoding.familiar.app.adapter.report

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import java.io.IOException

/** How the report leaves the app: the clipboard, and a file the person chose in the system picker (DEC-14). */
internal class ReportFiles(private val context: Context) {
    /** False when the phone refuses [text], for example because it is larger than the clipboard carries. */
    // reason: the system reports a text that is too large as a plain RuntimeException
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    fun copy(text: String): Boolean = try {
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard.setPrimaryClip(ClipData.newPlainText("Familiar", text))
        true
    } catch (_: RuntimeException) {
        false
    }

    /** Writes [bytes] to [target], replacing what is there; false when the place cannot be written. */
    // reason: the answer of every failure is the same, and the message could name a folder of the person
    @Suppress("SwallowedException")
    fun write(target: Uri, bytes: ByteArray): Boolean = try {
        val stream = context.contentResolver.openOutputStream(target, "wt")
        stream?.use { it.write(bytes) }
        stream != null
    } catch (_: IOException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
