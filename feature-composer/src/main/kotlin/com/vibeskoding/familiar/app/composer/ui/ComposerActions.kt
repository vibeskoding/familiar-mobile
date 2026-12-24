package com.vibeskoding.familiar.app.composer.ui

/** What the box can do. */
internal data class ComposerActions(val onSend: () -> Unit, val onQueue: () -> Unit, val onStop: () -> Unit)
