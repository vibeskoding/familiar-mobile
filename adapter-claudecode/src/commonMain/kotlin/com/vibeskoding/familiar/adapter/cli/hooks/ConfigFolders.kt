package com.vibeskoding.familiar.adapter.cli.hooks

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostLink

/**
 * Every configuration folder that the CLI may use on the computer: the one of this connection's environment and the one
 * of a login shell, which a profile can set to another place, each as it is named and without links. A folder that does
 * not exist yet is in the set as it is named.
 *
 * It fails when any of them is not known exactly, so a rule that protects these folders can refuse instead of working
 * with a set that is too small.
 */
public suspend fun configFolders(link: HostLink): Outcome<Set<String>, HostError> =
    link.run(HookScripts.FOLDERS, SCRIPT_TIMEOUT).flatMap { output ->
        val report = HostReport(output.stdout)
        val folders = REPORTED.map { report.first(it).orEmpty() }
        if (folders.all(::isPlainPath)) {
            Outcome.Success(folders.toSet())
        } else {
            Outcome.Failure(HostError.Failed("the configuration folder is not known"))
        }
    }

private val REPORTED = listOf("config", "login", "config-named", "login-named")
