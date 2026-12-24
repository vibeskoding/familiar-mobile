package com.vibeskoding.familiar.adapter.cli.sessions

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.FollowUse
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.files.RemoteFiles
import com.vibeskoding.familiar.host.terminal.TerminalChannel
import com.vibeskoding.familiar.host.terminal.TerminalSize
import com.vibeskoding.familiar.host.transport.ScriptOutput
import com.vibeskoding.familiar.host.transport.remoteScript
import kotlinx.coroutines.flow.Flow
import java.io.File
import kotlin.time.Duration

/** Runs each script in the wrapper of every remote script; `bin` in the folder [home] is on the search path. */
internal class HomeLink(private val home: File) : HostLink {
    override val files: RemoteFiles get() = error("not used")

    /** The input stays open until the script has ended, as the phone does it; closing it would end the script. */
    override suspend fun run(script: String, timeout: Duration): Outcome<ScriptOutput, HostError> {
        val process = ProcessBuilder("/bin/sh", "-s").apply {
            environment().clear()
            environment() += mapOf("HOME" to home.path, "PATH" to "${home.path}/bin:/usr/bin:/bin")
        }.start()
        val wrapped = checkNotNull(remoteScript(script, runId = 1, timeout).getOrNull())
        return process.outputStream.use { input ->
            input.write(wrapped.encodeToByteArray())
            input.flush()
            val text = process.inputStream.bufferedReader().readText()
            val problem = process.errorStream.bufferedReader().readText()
            Outcome.Success(ScriptOutput(process.waitFor(), text, problem))
        }
    }

    override fun follow(script: String, use: FollowUse): Flow<Outcome<String, HostError>> = error("not used")

    override suspend fun openTerminal(command: String, size: TerminalSize): Outcome<TerminalChannel, HostError> =
        error("not used")

    override suspend fun close() = Unit
}
