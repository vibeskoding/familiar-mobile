package com.vibeskoding.familiar.app.computers

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalWindowInfo
import com.vibeskoding.familiar.app.adapter.clipboard.ExpiringCopy
import com.vibeskoding.familiar.app.ui.computers.TextActions
import com.vibeskoding.familiar.ui.system.R as SystemR

/**
 * Copies and shares with the phone's own means. Only public text goes here: the key line and commands (DEC-116). A copy
 * expires ([ExpiringCopy]).
 */
internal fun textActionsOf(context: Context, copies: ExpiringCopy): TextActions = TextActions(
    copy = copies::copy,
    share = { text ->
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        context.startActivity(Intent.createChooser(send, context.getString(SystemR.string.share_title)))
    },
)

/** Android shows the clipboard only to the app in front, so an expired copy is cleared when the app is there again. */
@Composable
internal fun SettleCopies(copies: ExpiringCopy) {
    val isInFront = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(copies, isInFront) { if (isInFront) copies.settle() }
}
