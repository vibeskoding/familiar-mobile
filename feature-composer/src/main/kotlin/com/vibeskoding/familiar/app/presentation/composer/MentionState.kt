package com.vibeskoding.familiar.app.presentation.composer

import com.vibeskoding.familiar.core.compose.MentionEntry

/** The picker of files: the best [matches] so far, and whether more may come. */
internal data class MentionState(
    val matches: List<MentionEntry> = emptyList(),
    val loading: Boolean = true,
    val failed: Boolean = false,
)
