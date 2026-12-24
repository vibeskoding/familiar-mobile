package com.vibeskoding.familiar.host.files

import com.vibeskoding.familiar.core.files.AgentPlaces
import com.vibeskoding.familiar.core.files.DETECTION_BYTES
import com.vibeskoding.familiar.core.files.FileNode
import com.vibeskoding.familiar.core.files.NodeKind
import com.vibeskoding.familiar.core.files.PathAccess
import com.vibeskoding.familiar.core.files.PathRules
import com.vibeskoding.familiar.core.files.displayOrder
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostLink
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Finds the places of the agent on a computer; the adapter of the agent implements it. */
public fun interface AgentPlacesSource {
    public suspend fun find(link: HostLink): Outcome<AgentPlaces, FileError>
}

/** A file or folder the app may read. Only [ProjectFiles] makes one, after the rules and the person allowed it. */
public class ReadableEntry internal constructor(public val node: FileNode, public val inProject: Boolean)

/** What a path turned out to be. */
public sealed interface Located {
    public class Readable internal constructor(public val entry: ReadableEntry) : Located

    /** The path leads outside the project, to [target]; the person decides (US-067). */
    public class Outside internal constructor(private val entry: ReadableEntry) : Located {
        public val target: String get() = entry.node.path

        /** The person agreed to open it. */
        public fun agreed(): ReadableEntry = entry
    }

    /** A secret or a file of the agent; nothing of it was read. */
    public data object Refused : Located
}

/** One read asks for this much, so that Cancel and the first line never wait for a large file. */
public const val WINDOW_BYTES: Int = 64 * 1024

/** After this long without an answer a read fails. */
private val READ_TIMEOUT: Duration = 30.seconds

private fun RemoteKind.toNodeKind(): NodeKind = when (this) {
    RemoteKind.File -> NodeKind.File
    RemoteKind.Folder -> NodeKind.Folder
    RemoteKind.Link -> NodeKind.Link
    RemoteKind.Other -> NodeKind.Special
}

private fun RemoteEntry.toNode(): FileNode = FileNode(path, name, kind.toNodeKind(), size, modifiedAtMillis)

/** A name that would lead elsewhere can only come from a broken or hostile server. */
private fun RemoteEntry.isPlain(): Boolean = name.isNotEmpty() && name != "." && name != ".." && '/' !in name

private suspend fun <T> inTime(read: suspend () -> Outcome<T, FileError>): Outcome<T, FileError> =
    withTimeoutOrNull(READ_TIMEOUT) { read() } ?: Outcome.Failure(FileError.Host(HostError.TimedOut))

/**
 * The files of one project behind the access rules (pattern: proxy). Every path is resolved on the computer first, and
 * the rules judge the real path, so a link, `..` or another spelling cannot lead around them.
 */
public class ProjectFiles private constructor(
    private val files: RemoteFiles,
    public val rules: PathRules,
    /** Writes files that were found here. */
    public val saves: FileSaves,
    private val guard: EntryGuard,
) {
    /** Finds [path] and what may be done with it. A secret name is refused before the computer hears of it. */
    public suspend fun locate(path: String): Outcome<Located, FileError> {
        if (path.split('/').any(rules::isSecret)) return Outcome.Success(Located.Refused)
        return inTime { files.resolve(path) }.flatMap { real ->
            when (rules.accessTo(real)) {
                PathAccess.Protected -> Outcome.Success(Located.Refused)
                PathAccess.Allowed -> entryAt(real, inProject = true).map(Located::Readable)
                PathAccess.Outside -> entryAt(real, inProject = false).map(Located::Outside)
            }
        }
    }

    private suspend fun entryAt(real: String, inProject: Boolean): Outcome<ReadableEntry, FileError> =
        inTime { files.stat(real) }.map { found ->
            ReadableEntry(found.toNode().copy(path = real, name = real.substringAfterLast('/')), inProject)
        }

    /** Every entry of [folder] in display order. O(n log n) time, O(n) space for n entries. */
    public suspend fun children(folder: ReadableEntry): Outcome<List<FileNode>, FileError> {
        val nodes = ArrayList<FileNode>()
        var problem: FileError? = null
        files.list(folder.node.path).collect { page ->
            when (page) {
                is Outcome.Success -> page.value.filter { it.isPlain() }.mapTo(nodes) { it.toNode() }
                is Outcome.Failure -> problem = page.error
            }
        }
        return problem?.let { Outcome.Failure(it) } ?: Outcome.Success(displayOrder(nodes))
    }

    /**
     * Up to [length] bytes of [file] from [offset]. A pipe, a socket or a device is never read: it could block. Bytes
     * that came while the path led elsewhere are thrown away.
     */
    public suspend fun read(file: ReadableEntry, offset: Long, length: Int): Outcome<ByteArray, FileError> =
        readUnproven(file, offset, length).flatMap { bytes -> inTime { guard.check(file) }.map { bytes } }

    private suspend fun readUnproven(file: ReadableEntry, offset: Long, length: Int): Outcome<ByteArray, FileError> =
        when (file.node.kind) {
            NodeKind.File -> inTime { files.read(file.node.path, offset, length) }
            NodeKind.Folder, NodeKind.Link, NodeKind.Special -> Outcome.Failure(FileError.NotAllowed)
        }

    /** The first bytes of [file], enough to detect what it is. */
    public suspend fun head(file: ReadableEntry): Outcome<ByteArray, FileError> = read(file, 0L, DETECTION_BYTES)

    /**
     * Every byte of [file] as it is now, in windows of at most [WINDOW_BYTES]. The flow ends after its first failure,
     * and only a flow without one is the file: it fails with [FileError.Changed] when the content changed while it was
     * read or the path leads elsewhere before the first or after the last window. Cancelling it stops the read.
     */
    public fun wholeOf(file: ReadableEntry): Flow<Outcome<ByteArray, FileError>> = flow {
        when (val before = proven(file)) {
            is Outcome.Failure -> emit(before)

            is Outcome.Success -> {
                val size = before.value.size
                val read = emitWindows(file, size)
                if (read != null && (read != size || proven(file) != before)) emit(Outcome.Failure(FileError.Changed))
            }
        }
    }

    /** The facts of [file] on the computer, once its path is proven. */
    private suspend fun proven(file: ReadableEntry): Outcome<RemoteEntry, FileError> =
        inTime { guard.check(file) }.flatMap { inTime { files.stat(file.node.path) } }

    /** Emits the bytes until [size] and returns how many came, or null after it emitted a failure. */
    private suspend fun FlowCollector<Outcome<ByteArray, FileError>>.emitWindows(
        file: ReadableEntry,
        size: Long,
    ): Long? {
        var offset = 0L
        var last = -1
        while (offset < size && last != 0) {
            val window = readUnproven(file, offset, minOf(WINDOW_BYTES.toLong(), size - offset).toInt())
            emit(window)
            last = window.getOrNull()?.size ?: return null
            offset += last
        }
        return offset
    }

    public companion object {
        /** Opens the files of [project] over [link]. Without the places of the agent nothing opens (fail closed). */
        public suspend fun open(
            link: HostLink,
            project: String,
            places: AgentPlacesSource,
        ): Outcome<ProjectFiles, FileError> = places.find(link).flatMap { agent ->
            inTime { link.files.resolve(project) }.map { real ->
                val rules = PathRules(real, agent)
                val guard = EntryGuard(link.files, rules)
                ProjectFiles(link.files, rules, FileSaves(link, rules, guard), guard)
            }
        }
    }
}
