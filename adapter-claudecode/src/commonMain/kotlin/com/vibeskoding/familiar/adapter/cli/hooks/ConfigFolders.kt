package com.vibeskoding.familiar.adapter.cli.hooks

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostLink

/**
 * Every configuration folder that the CLI may use on the computer, as real paths: the one of this connection's
 * environment and the one of a login shell, which a profile can set to another place. A folder that does not exist yet
 * is in the set as it is named. It fails when the terminal's folder cannot be told, so a rule that protects these
 * folders can refuse instead of guessing.
 */
public suspend fun configFolders(link: HostLink): Outcome<Set<String>, HostError> =
    link.run(HookScripts.FOLDERS, SCRIPT_TIMEOUT).flatMap { output ->
        val report = HostReport(output.stdout)
        val terminal = report.first("login")?.takeIf(::isPlainPath)
        val connection = report.first("config")?.takeIf(::isPlainPath)
        if (terminal == null) {
            Outcome.Failure(HostError.Failed("the configuration folder is not known"))
        } else {
            Outcome.Success(setOfNotNull(connection, terminal))
        }
    }
