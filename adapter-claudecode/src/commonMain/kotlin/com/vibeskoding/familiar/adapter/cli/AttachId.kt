package com.vibeskoding.familiar.adapter.cli

/**
 * `claude attach <id>` with 6 to 64 lower-case hex digits that end at a non-word character. The word boundary is
 * written as an ASCII lookahead, so the result does not depend on the regex engine: `\b` follows the engine's own idea
 * of a word character (JavaScript's `\w` is ASCII, so the VS Code sibling accepts `99ee0aa8é`; whether Android's
 * ICU-backed engine does was not checked on a device).
 */
private val ATTACH_ID = Regex("claude attach ([0-9a-f]{6,64})(?![A-Za-z0-9_])")

/**
 * The short id in the output of a background start (`claude attach 99ee0aa8`), the first one when there are several, or
 * `null` when the text has none or is `null`. Time O(64 * n) = O(n) for n = text length (each start position tries at
 * most 64 digits); space O(1).
 */
public fun attachIdFrom(text: String?): String? = text?.let { ATTACH_ID.find(it)?.groupValues?.get(1) }

private val JOB_ID = Regex("[0-9a-f]{6,64}")

/** True for the short id of a background job; anything else never becomes a part of a script or a path. */
internal fun isJobId(id: String?): Boolean = id != null && JOB_ID.matches(id)
