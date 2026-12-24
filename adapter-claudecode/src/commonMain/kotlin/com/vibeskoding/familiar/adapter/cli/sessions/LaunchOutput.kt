package com.vibeskoding.familiar.adapter.cli.sessions

import com.vibeskoding.familiar.core.text.cleanName
import com.vibeskoding.familiar.host.transport.ScriptOutput

/** How much of the command's own error text is kept. */
private const val MAX_REASON_CHARS = 200

/** The fields of each line that a launch script printed, by its [LaunchMark]. */
internal fun linesOf(output: ScriptOutput): Map<String, List<String>> =
    output.stdout.lines().map { it.split('\t') }.associate { it.first() to it.drop(1) }

/** What the command said when it refused, on one clean line. */
internal fun reasonIn(text: String): String = cleanName(text.take(MAX_REASON_CHARS))
