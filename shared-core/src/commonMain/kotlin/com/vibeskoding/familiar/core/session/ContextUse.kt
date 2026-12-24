package com.vibeskoding.familiar.core.session

/**
 * How full a session's context window is. [compactAtTokens] is the computer's own auto-compact window for the model of
 * the session, or null when it was not read.
 */
public data class ContextUse(val usedTokens: Long, val limitTokens: Long, val compactAtTokens: Long? = null)
