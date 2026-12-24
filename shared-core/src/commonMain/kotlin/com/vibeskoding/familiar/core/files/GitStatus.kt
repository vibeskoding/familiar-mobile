package com.vibeskoding.familiar.core.files

/** What git says about a path, the most urgent first. [letter] is the badge; an ignored path has none. */
public enum class GitMark(public val letter: String) {
    Conflict("C"),
    Deleted("D"),
    Modified("M"),
    Added("A"),
    Renamed("R"),
    Untracked("U"),
    Ignored(""),
}

/** One path that git reports, relative to the top of the repository; [oldPath] is where a renamed file was. */
public data class GitChange(val path: String, val mark: GitMark, val oldPath: String? = null)

/** The branch line of the Explorer. [name] is null on a detached head; [upstream] is null without one. */
public data class GitBranch(
    val name: String? = null,
    val upstream: String? = null,
    val ahead: Int = 0,
    val behind: Int = 0,
)

/**
 * One answer of `git status`. [complete] is false when the answer was cut at a cap; the counts are then only a lower
 * bound and the line says "Many changes".
 */
public class GitStatus(public val branch: GitBranch, reported: List<GitChange>, public val complete: Boolean = true) {
    /** Every changed path without the ignored ones, in the order git gives them. */
    public val changes: List<GitChange> = reported.filter { it.mark != GitMark.Ignored }

    /** A folder that git reports as a whole ends in a slash: everything inside has its mark. */
    private val whole: Map<String, GitMark> =
        reported.filter { it.path.endsWith('/') }.associate { it.path.dropLast(1) to it.mark }
    private val exact: Map<String, GitMark> = reported.associate { it.path.removeSuffix("/") to it.mark }
    private val worst: Map<String, GitMark> = rollUp(changes)
    private val removed: Map<String, List<String>> = changes.filter { it.mark == GitMark.Deleted }
        .groupBy({ parentOf(it.path) }, { it.path.substringAfterLast('/') })

    /** The mark of the file or folder [path] itself, or of the folder above it that git reports as a whole. O(depth). */
    public fun markOf(path: String): GitMark? = exact[path] ?: ancestorsOf(path).firstNotNullOfOrNull { whole[it] }

    /** The most urgent mark below the folder [path], or null when nothing in it changed. O(1). */
    public fun worstIn(path: String): GitMark? = worst[path]

    /** Names of the deleted files that were directly in the folder [path]; the top folder is an empty text. O(1). */
    public fun deletedIn(path: String): List<String> = removed[path].orEmpty()
}

private fun parentOf(path: String): String = path.substringBeforeLast('/', missingDelimiterValue = "")

/** The folders above [path], the nearest first, without the top folder. */
private fun ancestorsOf(path: String): Sequence<String> =
    generateSequence(parentOf(path)) { parentOf(it) }.takeWhile { it.isNotEmpty() }

/** O(changes * depth) time and space. */
private fun rollUp(changes: List<GitChange>): Map<String, GitMark> {
    val worst = HashMap<String, GitMark>()
    for (change in changes) {
        for (folder in ancestorsOf(change.path.removeSuffix("/")) + "") {
            val known = worst[folder]
            if (known == null || change.mark < known) worst[folder] = change.mark
        }
    }
    return worst
}

/** Fields before the path in a record of each kind of `--porcelain=v2`. */
private const val CHANGED_FIELDS = 8
private const val RENAMED_FIELDS = 9
private const val UNMERGED_FIELDS = 10
private const val PREFIX = 2
private const val HEAD = "# branch.head "
private const val UPSTREAM = "# branch.upstream "
private const val AHEAD_BEHIND = "# branch.ab "
private const val DETACHED = "(detached)"

private fun pathAfter(record: String, fields: Int): String? =
    record.split(" ", limit = fields + 1).getOrNull(fields)?.takeIf { it.isNotEmpty() }

/** The two letters after the kind: the index and the work tree. */
private fun markOf(record: String): GitMark {
    val states = record.drop(PREFIX).take(PREFIX)
    return when {
        'D' in states -> GitMark.Deleted
        'A' in states || 'C' in states -> GitMark.Added
        'R' in states -> GitMark.Renamed
        else -> GitMark.Modified
    }
}

private fun GitBranch.with(header: String): GitBranch = when {
    header.startsWith(HEAD) -> copy(name = header.removePrefix(HEAD).takeIf { it != DETACHED })

    header.startsWith(UPSTREAM) -> copy(upstream = header.removePrefix(UPSTREAM))

    header.startsWith(AHEAD_BEHIND) -> {
        val counts = header.removePrefix(AHEAD_BEHIND).split(' ').map { it.drop(1).toIntOrNull() ?: 0 }
        copy(ahead = counts.getOrElse(0) { 0 }, behind = counts.getOrElse(1) { 0 })
    }

    else -> this
}

/** The change in [record]; [next] is the record after it, which holds the old path of a rename. */
private fun changeOf(record: String, next: String?): GitChange? = when (record.firstOrNull()) {
    '1' -> pathAfter(record, CHANGED_FIELDS)?.let { GitChange(it, markOf(record)) }
    '2' -> pathAfter(record, RENAMED_FIELDS)?.let { GitChange(it, markOf(record), oldPath = next) }
    'u' -> pathAfter(record, UNMERGED_FIELDS)?.let { GitChange(it, GitMark.Conflict) }
    '?' -> pathAfter(record, 1)?.let { GitChange(it, GitMark.Untracked) }
    '!' -> pathAfter(record, 1)?.let { GitChange(it, GitMark.Ignored) }
    else -> null
}

/**
 * Reads the output of `git status --porcelain=v2 -z --branch`: records end in a zero character, so a path keeps its
 * spaces, newlines and Unicode. A record without its end, which a byte cap leaves behind, is dropped and the answer
 * counts as cut; so does a list of more than [maxPaths]. An unknown record is skipped. O(n) time and space.
 */
public fun parseGitStatus(output: String, maxPaths: Int): GitStatus {
    val records = output.split('\u0000')
    var branch = GitBranch()
    val changes = ArrayList<GitChange>()
    var at = 0
    // The last piece is what follows the last zero character: empty unless the output was cut.
    while (at < records.lastIndex && changes.size <= maxPaths) {
        val record = records[at]
        if (record.startsWith('#')) branch = branch.with(record) else changeOf(record, records[at + 1])?.let(changes::add)
        at += if (record.startsWith('2')) 2 else 1
    }
    val complete = records.last().isEmpty() && changes.size <= maxPaths
    return GitStatus(branch, changes.take(maxPaths), complete)
}
