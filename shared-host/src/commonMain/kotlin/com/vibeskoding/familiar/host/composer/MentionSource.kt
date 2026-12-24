package com.vibeskoding.familiar.host.composer

import com.vibeskoding.familiar.core.compose.MentionEntry
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.text.shellQuote
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostConnections
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.takeWhile

/** Folders that hold copies, history or build output. They are not listed (DEC-197). */
private val SKIPPED = listOf(
    ".git",
    ".hg",
    ".svn",
    "node_modules",
    "dist",
    "out",
    "build",
    "target",
    ".gradle",
    ".cache",
    ".venv",
    "__pycache__",
)

/**
 * Lists files and links first, then folders with a slash at the end. `find` names a link and does not enter it, so
 * nothing leads out of the folder or in a circle. A name with a line feed would look like two and is left out.
 */
internal fun listingScript(folder: String): Outcome<String, HostError> {
    val quoted = shellQuote(folder).getOrNull() ?: return Outcome.Failure(HostError.Rejected("folder name"))
    val names = SKIPPED.joinToString(" -o ") { "-name '$it'" }
    val skip = """\( -type d \( $names \) -o -name '*${'\n'}*' \) -prune"""
    return Outcome.Success(
        """
        |cd -- $quoted || exit 1
        |find . $skip -o \( -type f -o -type l \) -print 2>/dev/null
        |find . $skip -o -type d -print 2>/dev/null | sed 's,$,/,'
        |exit 0
        """.trimMargin(),
    )
}

/** Names the files of a folder on a computer while the picker is open. Cancelling the collection ends the listing. */
public class MentionSource(private val connections: HostConnections) {
    /**
     * The files and folders below [folder], more with every item. The list is copied each time it doubled, so the whole
     * listing costs O(entries).
     */
    public fun list(computerId: Long, folder: String): Flow<MentionListing> = flow {
        val script = listingScript(folder)
        val link = connections.link(computerId)
        when {
            script is Outcome.Failure -> emit(MentionListing.Failed(script.error))
            link is Outcome.Failure -> emit(MentionListing.Failed(link.error))
            script is Outcome.Success && link is Outcome.Success -> emitEntries(link.value.follow(script.value))
        }
    }

    private suspend fun FlowCollector<MentionListing>.emitEntries(lines: Flow<Outcome<String, HostError>>) {
        val found = ArrayList<MentionEntry>()
        var showAt = FIRST_BATCH
        var failure: HostError? = null
        lines.takeWhile { found.size < MAX_ENTRIES }.collect { line ->
            when (line) {
                is Outcome.Failure -> failure = line.error
                is Outcome.Success -> MentionEntry.of(line.value)?.let(found::add)
            }
            if (found.size >= showAt) {
                showAt = found.size * 2
                emit(MentionListing.Found(found.toList(), complete = false))
            }
        }
        val broken = failure
        val all = MentionListing.Found(found.toList(), complete = true)
        emit(if (broken == null) all else MentionListing.Failed(broken))
    }

    private companion object {
        const val FIRST_BATCH = 200

        /** Technical safeguard: a computer that never stops naming files must not fill the phone's memory. */
        const val MAX_ENTRIES = 200_000
    }
}
