package com.vibeskoding.familiar.app.ui.sessions

/** How the list shows its rows: the time the ages count from, and whether a row names its computer. */
internal data class RowContext(val nowMillis: Long, val showsComputer: Boolean)
