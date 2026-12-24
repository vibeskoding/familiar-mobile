package com.vibeskoding.familiar.adapter.cli.files

import com.vibeskoding.familiar.adapter.cli.hooks.configFolders
import com.vibeskoding.familiar.core.files.AgentPlaces
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.core.result.mapError
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.files.AgentPlacesSource
import com.vibeskoding.familiar.host.files.FileError
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private const val DEFAULT_FOLDER = ".claude"
private const val ACCOUNT_FILE = ".claude.json"
private val TIMEOUT: Duration = 10.seconds

private const val HOME_SCRIPT = "printf '%s' \"${'$'}HOME\""

/**
 * The configuration folders of the CLI (SR-19): the ones it may use, as [configFolders] tells them, and the default
 * one,
 * which can still hold a sign-in when another one is in use. The default one counts as written and as resolved, so a
 * folder that is itself a link is recognised either way. When any of them cannot be told, the search fails and no file
 * opens. It only learns where the folders are; it opens nothing in them.
 */
public class CliPlaces : AgentPlacesSource {
    override suspend fun find(link: HostLink): Outcome<AgentPlaces, FileError> =
        configFolders(link).mapError(FileError::Host).flatMap { used ->
            defaultFolder(link).flatMap { folder ->
                realPathOf(link, folder).map { real -> AgentPlaces(used + folder + real, ACCOUNT_FILE) }
            }
        }

    private suspend fun defaultFolder(link: HostLink): Outcome<String, FileError> =
        link.run(HOME_SCRIPT, TIMEOUT).mapError(FileError::Host).flatMap { output ->
            if (output.exitCode == 0 && output.stdout.startsWith('/')) {
                Outcome.Success("${output.stdout.trimEnd('/')}/$DEFAULT_FOLDER")
            } else {
                Outcome.Failure(FileError.Host(HostError.Failed("the home folder is not known")))
            }
        }

    /** A folder that does not exist yet has only its written path; any other failure leaves the rules unknown. */
    private suspend fun realPathOf(link: HostLink, folder: String): Outcome<String, FileError> {
        val real = link.files.resolve(folder)
        return if (real.errorOrNull() == FileError.NotFound) Outcome.Success(folder) else real
    }
}
