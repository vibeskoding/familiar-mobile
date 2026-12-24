package com.vibeskoding.familiar.app.ui.projects

import androidx.compose.runtime.Immutable

/** What the person can do in the folder picker. */
@Immutable
internal data class FolderActions(
    val onType: (String) -> Unit,
    val onSubmit: (text: String, onOpened: () -> Unit) -> Unit,
    val onOpen: (String) -> Unit,
    val onToggleHidden: () -> Unit,
    val onUse: (String) -> Unit,
    val onBack: () -> Unit,
)
