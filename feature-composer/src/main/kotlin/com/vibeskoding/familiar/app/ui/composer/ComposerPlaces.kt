package com.vibeskoding.familiar.app.ui.composer

/** The places outside the message box that answer a command. */
internal data class ComposerPlaces(val sessions: () -> Unit, val terminal: () -> Unit)
