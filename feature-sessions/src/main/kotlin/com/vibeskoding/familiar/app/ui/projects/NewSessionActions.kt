package com.vibeskoding.familiar.app.ui.projects

import androidx.compose.runtime.Immutable

/** What the person can do on the New session screen. */
@Immutable
internal data class NewSessionActions(
    val onProject: () -> Unit,
    val onStart: () -> Unit,
    val onCancel: () -> Unit,
    val onBack: () -> Unit,
)
