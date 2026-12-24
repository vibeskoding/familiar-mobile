package com.vibeskoding.familiar.host.files

import com.vibeskoding.familiar.core.files.PathAccess
import com.vibeskoding.familiar.core.files.PathRules
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.core.result.mapError
import com.vibeskoding.familiar.core.text.shellQuote
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostLink
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** What decides whether a file may be edited (US-086). */
public data class WriteFacts(
    val writable: Boolean,
    val ownedByLogin: Boolean,
    /** The same content has another name too, which a save would cut loose. */
    val hardLinked: Boolean,
)

private val FACTS_TIMEOUT: Duration = 10.seconds

/** A slow connection needs time for the content; after this the save counts as cut. */
private val SAVE_TIMEOUT: Duration = 2.minutes

/** Names that are tried for a copy before the save gives up. */
private const val MAX_COPIES = 99

private const val WRITABLE = "writable"
private const val OWNED = "owned"
private const val LINKED = "linked"

private fun factsScript(quoted: String) = """
    file=$quoted
    [ -f "${'$'}file" ] || exit 1
    if [ -w "${'$'}file" ]; then echo $WRITABLE; fi
    if [ -O "${'$'}file" ]; then echo $OWNED; fi
    if [ -n "${'$'}(find "${'$'}file" -prune -links +1 2>/dev/null)" ]; then echo $LINKED; fi
""".trimIndent()

/** Writes files of one project. Only a [ReadableEntry] can be saved, so the access rules hold for a save too. */
public class FileSaves internal constructor(
    private val link: HostLink,
    private val rules: PathRules,
    private val guard: EntryGuard,
) {
    public suspend fun facts(file: ReadableEntry): Outcome<WriteFacts, FileError> =
        shellQuote(file.node.path).mapError { FileError.NotFound }.flatMap { quoted ->
            link.run(factsScript(quoted), FACTS_TIMEOUT).mapError(FileError::Host).flatMap { output ->
                val facts = output.stdout.lines()
                if (output.exitCode == 0) {
                    Outcome.Success(WriteFacts(WRITABLE in facts, OWNED in facts, LINKED in facts))
                } else {
                    Outcome.Failure(FileError.NotFound)
                }
            }
        }

    /** Replaces the content of [file], which must still have the digest [expectedSha256]. */
    public suspend fun save(file: ReadableEntry, bytes: ByteArray, expectedSha256: String): Outcome<Saved, FileError> =
        inTime { guard.check(file).flatMap { link.files.replace(file.node.path, bytes, expectedSha256) } }

    /** Writes [bytes] to a new file beside [file] and returns its name. It never replaces a file. */
    public suspend fun saveBeside(file: ReadableEntry, bytes: ByteArray): Outcome<String, FileError> {
        val folder = file.node.path.substringBeforeLast('/')
        return inTime { link.files.resolve(folder) }.flatMap { real ->
            if (real == folder) createIn(folder, file.node.name, bytes) else Outcome.Failure(FileError.NotAllowed)
        }
    }

    private suspend fun createIn(folder: String, original: String, bytes: ByteArray): Outcome<String, FileError> {
        var last: Outcome<String, FileError> = Outcome.Failure(FileError.Changed)
        var number = 1
        while (last.errorOrNull() == FileError.Changed && number <= MAX_COPIES) {
            val name = copyName(original, number++)
            last = if (rules.accessTo("$folder/$name") == PathAccess.Protected) {
                Outcome.Failure(FileError.NotAllowed)
            } else {
                inTime { link.files.replace("$folder/$name", bytes, expectedSha256 = null) }.map { name }
            }
        }
        return last
    }

    private suspend fun <T> inTime(write: suspend () -> Outcome<T, FileError>): Outcome<T, FileError> =
        withTimeoutOrNull(SAVE_TIMEOUT) { write() } ?: Outcome.Failure(FileError.Host(HostError.TimedOut))
}

/** `notes.md` becomes `notes-copy.md`, then `notes-copy-2.md`; the ending stays, so the copy opens the same way. */
private fun copyName(name: String, number: Int): String {
    val dot = name.lastIndexOf('.').takeIf { it > 0 } ?: name.length
    val suffix = if (number == 1) "-copy" else "-copy-$number"
    return name.substring(0, dot) + suffix + name.substring(dot)
}
