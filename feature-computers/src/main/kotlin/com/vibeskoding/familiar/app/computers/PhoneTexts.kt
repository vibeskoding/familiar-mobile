package com.vibeskoding.familiar.app.computers

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import com.vibeskoding.familiar.app.ui.computers.TextActions
import com.vibeskoding.familiar.ui.system.R as SystemR

/** Copies and shares with the phone's own means. Only public text goes here: the key line and commands (DEC-116). */
internal fun textActionsOf(context: Context): TextActions = TextActions(
    copy = { text ->
        val clip = ClipData.newPlainText(context.getString(SystemR.string.phone_key), text)
        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
    },
    share = { text ->
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        context.startActivity(Intent.createChooser(send, context.getString(SystemR.string.share_title)))
    },
)
