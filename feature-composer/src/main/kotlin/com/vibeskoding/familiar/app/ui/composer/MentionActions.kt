package com.vibeskoding.familiar.app.ui.composer

import com.vibeskoding.familiar.core.compose.MentionEntry

/** What the picker can do. */
internal data class MentionActions(
    val onPick: (MentionEntry) -> Unit,
    val onRetry: () -> Unit,
    val onDismiss: () -> Unit,
)
