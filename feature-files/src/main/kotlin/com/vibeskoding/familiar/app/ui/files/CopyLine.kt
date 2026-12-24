package com.vibeskoding.familiar.app.ui.files

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.files.R
import com.vibeskoding.familiar.app.presentation.files.CopyProblem
import com.vibeskoding.familiar.app.presentation.files.CopyState
import com.vibeskoding.familiar.core.format.formatBytes
import com.vibeskoding.familiar.ui.system.component.FamiliarButton

/** A screen reader says the message when it appears. */
internal val LiveMessage = Modifier.semantics { liveRegion = LiveRegionMode.Polite }

/** How far the copy to the phone is, and how it ended (US-068). */
@Composable
internal fun CopyLine(copy: CopyState, onDismiss: () -> Unit) {
    when (copy) {
        CopyState.None -> Unit

        is CopyState.Running -> StatusLine(
            stringResource(R.string.files_copy_running, formatBytes(copy.writtenBytes), formatBytes(copy.totalBytes)),
        ) { FamiliarButton(stringResource(R.string.files_cancel), onDismiss) }

        CopyState.Done -> Ended(R.string.files_copy_done, onDismiss)

        is CopyState.Failed -> Ended(
            when (copy.problem) {
                CopyProblem.Changed -> R.string.files_copy_changed
                CopyProblem.Unread -> R.string.files_copy_unread
                CopyProblem.Unwritten -> R.string.files_copy_unwritten
            },
            onDismiss,
        )
    }
}

@Composable
private fun Ended(text: Int, onDismiss: () -> Unit) = StatusLine(stringResource(text), LiveMessage) {
    FamiliarButton(stringResource(R.string.files_close), onDismiss)
}
