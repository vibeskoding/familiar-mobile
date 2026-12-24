package com.vibeskoding.familiar.host.session

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.FollowUse
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.files.RemoteFiles
import com.vibeskoding.familiar.host.terminal.TerminalChannel
import com.vibeskoding.familiar.host.terminal.TerminalSize
import com.vibeskoding.familiar.host.transport.ScriptOutput
import kotlinx.coroutines.flow.Flow
import kotlin.time.Duration

/** A link for code that only passes it on; every use fails the test. */
internal object UnusedLink : HostLink {
    override val files: RemoteFiles get() = error("not used")

    override fun follow(script: String, use: FollowUse): Flow<Outcome<String, HostError>> = error("not used")

    override suspend fun openTerminal(command: String, size: TerminalSize): Outcome<TerminalChannel, HostError> =
        error("not used")

    override suspend fun run(script: String, timeout: Duration): Outcome<ScriptOutput, HostError> = error("not used")

    override suspend fun close() = Unit
}
