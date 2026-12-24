package com.vibeskoding.familiar.core.session

/** One session as every screen shows it: the host's [row], and the [computerLabel] the person gave the computer. */
public data class SessionEntry(val ref: SessionRef, val computerLabel: String, val row: SessionRow)
