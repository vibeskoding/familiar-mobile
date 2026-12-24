package com.vibeskoding.familiar.app.computers

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.PersistableBundle
import com.vibeskoding.familiar.app.ui.computers.TextActions
import com.vibeskoding.familiar.ui.system.R as SystemR

/**
 * Copies and shares with the phone's own means. Only public text goes here: the key line and commands (DEC-116). A copy
 * is still marked as sensitive, so Android shows no preview of it (US-003.5).
 */
internal fun textActionsOf(context: Context): TextActions = TextActions(
    copy = { text ->
        val clip = ClipData.newPlainText(context.getString(SystemR.string.phone_key), text)
        clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
    },
    share = { text ->
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        context.startActivity(Intent.createChooser(send, context.getString(SystemR.string.share_title)))
    },
)
