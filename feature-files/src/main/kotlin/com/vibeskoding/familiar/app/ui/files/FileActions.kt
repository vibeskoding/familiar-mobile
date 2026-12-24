package com.vibeskoding.familiar.app.ui.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.core.document.Picture
import com.vibeskoding.familiar.core.files.FileNode

/** What the file screen asks of the app around it. */
@Immutable
data class FileActions(
    val onBack: () -> Unit,
    val onCopy: (String) -> Unit,
    val onMention: (FileNode) -> Unit,
    /** Opens the editor; it says itself when the file must stay read-only. */
    val onEdit: () -> Unit,
    /** Asks for a place on the phone for a copy of the file. */
    val onSaveCopy: (FileNode) -> Unit,
    /** A link of a document was tapped; the target is as written there. */
    val onLink: (String) -> Unit,
    /** Draws a decoded picture with a label for a screen reader; only the wiring knows its pixels. */
    val drawPicture: @Composable (picture: Picture, label: String) -> Unit,
)
