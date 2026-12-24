package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.session.BackgroundOff

/**
 * The command's own words, recorded by familiar-vscode on 2.1.357 and 2.1.138 (2026-12-25). Each pattern is a fixed
 * text with at most one short part that varies, so a long output costs no more than its length.
 */
private val REFUSALS: Map<Regex, BackgroundOff> = mapOf(
    Regex("is disabled by the 'disableAgentView' setting") to BackgroundOff.Setting,
    Regex("is disabled by CLAUDE_CODE_DISABLE_AGENT_VIEW") to BackgroundOff.Environment,
    Regex("unknown option '--(?:json|all|bg)'") to BackgroundOff.TooOld,
    Regex("'[^']{1,40}' is not enabled\\. If this is unexpected") to BackgroundOff.NotEnabled,
)

/** Why the command refused with [text], or null when that says something else. O(length). */
internal fun backgroundRefusalIn(text: String): BackgroundOff? =
    REFUSALS.entries.firstOrNull { (words, _) -> words.containsMatchIn(text) }?.value
