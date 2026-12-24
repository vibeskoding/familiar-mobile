package com.vibeskoding.familiar.adapter.cli.sessions

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.FollowUse
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.files.RemoteFiles
import com.vibeskoding.familiar.host.terminal.TerminalChannel
import com.vibeskoding.familiar.host.terminal.TerminalSize
import com.vibeskoding.familiar.host.transport.ScriptOutput
import kotlinx.coroutines.flow.Flow
import java.io.File
import kotlin.time.Duration

/** Runs each script in a real shell whose home folder is [home], where `bin` is on the search path. */
internal class HomeLink(private val home: File) : HostLink {
    override val files: RemoteFiles get() = error("not used")

    override suspend fun run(script: String, timeout: Duration): Outcome<ScriptOutput, HostError> {
        val process = ProcessBuilder("/bin/sh", "-s").apply {
            environment().clear()
            environment() += mapOf("HOME" to home.path, "PATH" to "${home.path}/bin:/usr/bin:/bin")
        }.start()
        process.outputStream.bufferedWriter().use { it.write(script) }
        val text = process.inputStream.bufferedReader().readText()
        val problem = process.errorStream.bufferedReader().readText()
        return Outcome.Success(ScriptOutput(process.waitFor(), text, problem))
    }

    override fun follow(script: String, use: FollowUse): Flow<Outcome<String, HostError>> = error("not used")

    override suspend fun openTerminal(command: String, size: TerminalSize): Outcome<TerminalChannel, HostError> =
        error("not used")

    override suspend fun close() = Unit
}
