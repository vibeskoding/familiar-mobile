package com.vibeskoding.familiar.app.ui.files

import com.vibeskoding.familiar.core.files.FileNode

/** What the file screen asks of the app around it. */
data class FileActions(
    val onBack: () -> Unit,
    val onCopy: (String) -> Unit,
    val onMention: (FileNode) -> Unit,
    /** A link of a document was tapped; the target is as written there. */
    val onLink: (String) -> Unit,
)
