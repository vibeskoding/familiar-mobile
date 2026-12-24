package com.vibeskoding.familiar.app

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.io.File
import kotlin.system.exitProcess

private const val CRASH_FILE = "last-crash.txt"
private const val MAX_TRACE_CHARS = 60_000
private const val EXIT_CODE = 10
private const val PADDING_PX = 48

/**
 * Debug builds only: keeps the last uncaught exception and shows it, so a crash on a real phone can be reported with a
 * screenshot, without developer options. A provider, because providers start before the application's own onCreate.
 */
class CrashReporter : ContentProvider() {
    /**
     * Replaces the system's handler on purpose: called first, it ends the process before the crash screen starts, and
     * called after, it covers that screen with its own dialog.
     */
    @SuppressLint("DefaultUncaughtExceptionDelegation")
    override fun onCreate(): Boolean {
        val app = context?.applicationContext ?: return false
        Thread.setDefaultUncaughtExceptionHandler { _, error ->
            val trace = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), ${Build.MODEL}\n" +
                error.stackTraceToString().take(MAX_TRACE_CHARS)
            File(app.filesDir, CRASH_FILE).writeText(trace)
            app.startActivity(
                Intent(app, CrashActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
            )
            Process.killProcess(Process.myPid())
            exitProcess(EXIT_CODE)
        }
        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<String>?,
        selection: String?,
        args: Array<String>?,
        sort: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, args: Array<String>?): Int = 0

    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<String>?): Int = 0
}

/** Shows the kept crash, in its own process so that whatever crashed the app cannot take it down too. */
class CrashActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val file = File(filesDir, CRASH_FILE)
        val trace = if (file.exists()) file.readText() else "No crash recorded."
        val copy = Button(this).apply {
            setText(android.R.string.copy)
            setOnClickListener {
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                clipboard?.setPrimaryClip(ClipData.newPlainText("crash", trace))
            }
        }
        val body = TextView(this).apply {
            text = trace
            textSize = 11f
            setTextIsSelectable(true)
        }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(PADDING_PX, PADDING_PX * 3, PADDING_PX, PADDING_PX)
            addView(copy)
            addView(ScrollView(context).apply { addView(body) })
        }
        setContentView(column)
    }
}
