package com.vibeskoding.familiar.app.ui.sessions

/** Where the menu of a session leads to. */
internal class MenuTargets(
    val actions: SessionListActions,
    val onDialog: (ListDialog) -> Unit,
    val onDetails: () -> Unit,
)
