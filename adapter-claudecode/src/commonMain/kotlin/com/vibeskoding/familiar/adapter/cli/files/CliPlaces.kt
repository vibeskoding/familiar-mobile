package com.vibeskoding.familiar.adapter.cli.files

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
import com.vibeskoding.familiar.host.transport.ScriptOutput
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private const val DEFAULT_FOLDER = ".claude"
private const val ACCOUNT_FILE = ".claude.json"
private val TIMEOUT: Duration = 10.seconds

/** Prints the home folder and the configuration folder that the variable names, each on its own line. */
private const val PLACES_SCRIPT = """printf '%s\n%s\n' "${'$'}HOME" "${'$'}CLAUDE_CONFIG_DIR""""

/**
 * The configuration folders of the CLI: the default one and the one `CLAUDE_CONFIG_DIR` names (SR-19). Each counts as
 * written and as resolved, so a folder that is itself a link is recognised either way. It only learns where the
 * folders are; it opens nothing in them.
 */
public class CliPlaces : AgentPlacesSource {
    override suspend fun find(link: HostLink): Outcome<AgentPlaces, FileError> =
        link.run(PLACES_SCRIPT, TIMEOUT).flatMap(::foldersOf).mapError(FileError::Host).flatMap { folders ->
            folders.fold(noPlaces) { known, folder ->
                known.flatMap { places -> realPathOf(link, folder).map { places.with(folder, it) } }
            }
        }

    private fun AgentPlaces.with(vararg more: String): AgentPlaces = copy(folders = folders + more)

    private val noPlaces: Outcome<AgentPlaces, FileError> = Outcome.Success(AgentPlaces(emptySet(), ACCOUNT_FILE))

    /** A folder that does not exist yet has only its written path; any other failure leaves the rules unknown. */
    private suspend fun realPathOf(link: HostLink, folder: String): Outcome<String, FileError> {
        val real = link.files.resolve(folder)
        return if (real.errorOrNull() == FileError.NotFound) Outcome.Success(folder) else real
    }

    private fun foldersOf(output: ScriptOutput): Outcome<List<String>, HostError> {
        val (home, named) = output.stdout.split('\n').let { it.first() to it.getOrElse(1) { "" } }
        return if (output.exitCode == 0 && home.startsWith('/')) {
            Outcome.Success(listOfNotNull("${home.trimEnd('/')}/$DEFAULT_FOLDER", named.takeIf { it.startsWith('/') }))
        } else {
            Outcome.Failure(HostError.Failed("the home folder is not known"))
        }
    }
}
