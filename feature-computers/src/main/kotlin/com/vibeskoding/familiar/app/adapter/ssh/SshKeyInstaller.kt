package com.vibeskoding.familiar.app.adapter.ssh

import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.connection.OwnedLink
import com.vibeskoding.familiar.host.transport.HostKey
import com.vibeskoding.familiar.host.transport.HostTimings
import com.vibeskoding.familiar.host.transport.KeyInstallError
import com.vibeskoding.familiar.host.transport.KeyInstaller
import com.vibeskoding.familiar.host.transport.appendKeyScript

/** [KeyInstaller] over one SSH connection that is signed in with the password and closed after the line is added. */
internal class SshKeyInstaller(private val connector: SshjConnector) : KeyInstaller {
    override suspend fun install(
        address: SshAddress,
        pinned: HostKey,
        password: CharArray,
        line: String,
    ): Outcome<Unit, KeyInstallError> {
        val opened = try {
            connector.connectWithPassword(address, pinned, password)
        } finally {
            password.fill(Char.MIN_VALUE)
        }
        return opened.flatMap { add(it, line) }
    }

    private suspend fun add(link: OwnedLink, line: String): Outcome<Unit, KeyInstallError> = try {
        val output = link.run(appendKeyScript(line), HostTimings.answer).getOrNull()
        if (output?.exitCode == 0) Outcome.Success(Unit) else Outcome.Failure(KeyInstallError.NotWritten)
    } finally {
        link.close()
    }
}
