package com.vibeskoding.familiar.ui.system.render

import android.content.ClipData
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.core.render.pasteSafe
import com.vibeskoding.familiar.ui.system.component.IconAction
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Long enough to be seen by an eye that was on the text. */
private val CHECK_TIME = 1_500.milliseconds

/** What goes on the clipboard: the text, and the same with its formatting when there is any. */
internal class Copied(val plain: String, val html: String? = null)

internal enum class CopyState { Ready, Done, Failed }

/**
 * Puts texts on the clipboard; [state] says for a moment how the last one went (US-230.4). No control character goes
 * there but a tab and a line feed.
 */
internal class Copier(private val state: () -> CopyState, val copy: (Copied) -> Unit) {
    val isDone: Boolean get() = state() == CopyState.Done
    val hasFailed: Boolean get() = state() == CopyState.Failed
}

@Composable
internal fun rememberCopier(): Copier {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf(CopyState.Ready) }
    var copies by remember { mutableIntStateOf(0) }
    LaunchedEffect(copies) {
        delay(CHECK_TIME)
        state = CopyState.Ready
    }
    return remember(clipboard, scope) {
        Copier({ state }) { copied ->
            val plain = pasteSafe(copied.plain)
            val data = copied.html?.let { ClipData.newHtmlText(null, plain, pasteSafe(it)) }
                ?: ClipData.newPlainText(null, plain)
            scope.launch {
                // The system takes a clip only up to a size of its own; what it says then is an exception.
                state = runCatching { clipboard.setClipEntry(ClipEntry(data)) }
                    .fold({ CopyState.Done }, { CopyState.Failed })
                // Each copy starts the time again.
                copies++
            }
        }
    }
}

/** A button that copies with [copier] and shows how it went, which is named too; [label] says what is copied. */
@Composable
internal fun CopyButton(copier: Copier, label: String, modifier: Modifier = Modifier, copied: () -> Copied) {
    val icon = when {
        copier.isDone -> FamiliarIcon.Check
        copier.hasFailed -> FamiliarIcon.Error
        else -> FamiliarIcon.ContentCopy
    }
    val name = when {
        copier.isDone -> stringResource(R.string.render_copied)
        copier.hasFailed -> stringResource(R.string.render_copy_failed)
        else -> label
    }
    IconAction(icon = icon, label = name, onClick = { copier.copy(copied()) }, modifier = modifier)
}

/** A [CopyButton] that copies the plain [text]. */
@Composable
internal fun CopyAction(label: String, modifier: Modifier = Modifier, text: () -> String) {
    CopyButton(rememberCopier(), label, modifier) { Copied(text()) }
}
