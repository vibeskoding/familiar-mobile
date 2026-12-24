package com.vibeskoding.familiar.app.ui.files

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.core.files.FileNode

/** What the Explorer asks of the app around it. */
@Immutable
data class ExplorerActions(
    val onBack: () -> Unit,
    val onChanges: () -> Unit,
    val onCopyPath: (FileNode) -> Unit,
    val onMention: (FileNode) -> Unit,
)
