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
import com.vibeskoding.familiar.ui.system.component.IconAction
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/** Long enough to be seen by an eye that was on the text. */
private val CHECK_TIME = 1_500.milliseconds

/** Puts a text on the clipboard. The system itself says that something was copied. */
@Composable
internal fun rememberCopy(): (String) -> Unit {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    return remember(clipboard, scope) {
        { text ->
            scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(null, text))) }
        }
    }
}

/** Copies [text] and shows a check for a moment, which is named too; [label] says what is copied. */
@Composable
internal fun CopyAction(label: String, modifier: Modifier = Modifier, text: () -> String) {
    val copy = rememberCopy()
    var copies by remember { mutableIntStateOf(0) }
    var isDone by remember { mutableStateOf(false) }
    LaunchedEffect(copies) {
        delay(CHECK_TIME)
        isDone = false
    }
    val icon = if (isDone) FamiliarIcon.Check else FamiliarIcon.ContentCopy
    val name = if (isDone) stringResource(R.string.render_copied) else label
    IconAction(
        icon = icon,
        label = name,
        onClick = {
            copy(text())
            isDone = true
            // Each copy starts the time again.
            copies++
        },
        modifier = modifier,
    )
}
