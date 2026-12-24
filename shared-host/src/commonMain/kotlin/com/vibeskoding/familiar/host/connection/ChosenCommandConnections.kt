package com.vibeskoding.familiar.host.connection

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.core.text.shellQuote
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.terminal.TerminalChannel
import com.vibeskoding.familiar.host.terminal.TerminalSize
import com.vibeskoding.familiar.host.transport.ScriptOutput
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlin.time.Duration

/** The variable a script reads the path from that the person typed for the command (US-011.4). */
private const val VARIABLE = "FAMILIAR_CLI"

/**
 * The connections of [inner], whose scripts that look for the command are told the path the person typed for that
 * computer (pattern: decorator). A script that does not read the variable is passed on unchanged, so no other command,
 * and no computer without a chosen path, sees any difference. [chosen] gives that path, or `null`.
 */
public class ChosenCommandConnections(
    private val inner: HostConnections,
    private val chosen: suspend (computerId: Long) -> String?,
) : HostConnections by inner {
    override suspend fun link(computerId: Long): Outcome<HostLink, HostError> =
        inner.link(computerId).map { ChosenCommandLink(it) { chosen(computerId) } }
}

private class ChosenCommandLink(private val link: HostLink, private val chosen: suspend () -> String?) :
    HostLink by link {
    override suspend fun run(script: String, timeout: Duration): Outcome<ScriptOutput, HostError> =
        link.run(told(script), timeout)

    override fun follow(script: String, use: FollowUse): Flow<Outcome<String, HostError>> =
        flow { emitAll(link.follow(told(script), use)) }

    override suspend fun openTerminal(command: String, size: TerminalSize): Outcome<TerminalChannel, HostError> =
        link.openTerminal(told(command), size)

    /** A path that cannot be quoted, one with a NUL character, is no path of any computer and is left out. */
    private suspend fun told(script: String): String {
        val quoted = if (VARIABLE in script) chosen()?.let { shellQuote(it).getOrNull() } else null
        return quoted?.let { "$VARIABLE=$it; export $VARIABLE\n$script" } ?: script
    }
}
