package com.vibeskoding.familiar.app.adapter.chat

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.net.toUri

/** Opens web pages in the browser of the phone (adapter). [noBrowser] is what to say when there is none. */
internal class WebPages(private val context: Context, private val noBrowser: String) {
    /** Opens [address], or says that no app can. */
    fun open(address: String) {
        val intent = Intent(Intent.ACTION_VIEW, address.toUri())
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, noBrowser, Toast.LENGTH_LONG).show()
        }
    }
}
