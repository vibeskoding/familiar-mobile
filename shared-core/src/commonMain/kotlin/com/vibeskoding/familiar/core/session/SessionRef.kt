package com.vibeskoding.familiar.core.session

import com.vibeskoding.familiar.core.model.SessionId

/** Names one session across every computer: the id of the saved computer and the session's id on it. */
public data class SessionRef(val computerId: Long, val sessionId: SessionId)
