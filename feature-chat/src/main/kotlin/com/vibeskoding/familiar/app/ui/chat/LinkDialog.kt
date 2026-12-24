package com.vibeskoding.familiar.app.ui.chat

import android.content.ClipData
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.chat.R
import com.vibeskoding.familiar.app.presentation.chat.LinkTarget
import com.vibeskoding.familiar.app.presentation.chat.shortenedInTheMiddle
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.ConfirmDialog
import com.vibeskoding.familiar.ui.system.component.ConfirmTexts
import kotlinx.coroutines.launch

/** An address in the dialog is at most this long; the whole one is what opens or is copied. */
private const val SHOWN_CHARS = 200

/** A longer host is cut in the middle: its end says whose it is. */
private const val HOST_CHARS = 80

/**
 * Shows where a link really leads before anything opens. The host is in the title, which never scrolls, so no address
 * is long enough to push it off the screen. What is no web page can only be copied.
 */
@Composable
internal fun LinkDialog(target: LinkTarget, onOpen: (String) -> Unit, onDone: () -> Unit) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val texts = when (target) {
        is LinkTarget.Web -> ConfirmTexts(
            stringResource(R.string.chat_link_title, shortenedInTheMiddle(target.host, HOST_CHARS)),
            shortenedInTheMiddle(target.shown, SHOWN_CHARS),
            stringResource(R.string.chat_link_open),
        )

        is LinkTarget.Other -> ConfirmTexts(
            stringResource(R.string.chat_link_other_title),
            shortenedInTheMiddle(target.shown, SHOWN_CHARS),
            stringResource(R.string.chat_link_copy),
        )
    }
    val confirm = {
        when (target) {
            is LinkTarget.Web -> onOpen(target.address)

            is LinkTarget.Other -> {
                val entry = ClipEntry(ClipData.newPlainText(null, target.shown))
                scope.launch { clipboard.setClipEntry(entry) }
            }
        }
        onDone()
    }
    ConfirmDialog(texts, confirm, onDone, ButtonWeight.Primary)
}
