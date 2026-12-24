package com.vibeskoding.familiar.host.files

import com.vibeskoding.familiar.core.files.ChangeSize
import com.vibeskoding.familiar.core.files.GitChange
import com.vibeskoding.familiar.core.files.PathAccess
import com.vibeskoding.familiar.core.files.PathRules
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.agent.HostError

/** What changed in one file since the last commit. */
public sealed interface ChangeDiff {
    /** The unified [diff] of git; not [complete] when it was cut at the cap of one answer. */
    public data class Text(val diff: String, val complete: Boolean) : ChangeDiff

    /** A binary file with its sizes in bytes; a side that does not exist has none. */
    public data class Binary(val before: Long?, val after: Long?) : ChangeDiff

    /** Only the name or the mode changed, or the file is empty. */
    public data object NoLines : ChangeDiff
}

/** A change the app may show. Only [ProjectChanges] makes one, after the rules and the person allowed it. */
public class ReadableChange internal constructor(internal val change: GitChange)

/** What the rules say about a change. */
public sealed interface LocatedChange {
    public class Readable internal constructor(public val change: ReadableChange) : LocatedChange

    /** The file is in the repository but outside the project, at [target]; the person decides (US-067). */
    public class Outside internal constructor(public val target: String, private val change: ReadableChange) :
        LocatedChange {
        /** The person agreed to see it. */
        public fun agreed(): ReadableChange = change
    }

    /** A secret or a file of the agent, now or before it was renamed; nothing of it is read. */
    public data object Refused : LocatedChange
}

/**
 * The changes in the repository of a project behind the access rules (pattern: proxy). Git shows a link as its text
 * and follows none, so the path it reports is the real one.
 */
public class ProjectChanges(private val git: GitReader, private val rules: PathRules) {
    public suspend fun list(): Outcome<GitAnswer, HostError> = git.status(rules.project)

    public suspend fun counts(): Outcome<Map<String, ChangeSize>, HostError> = git.counts(rules.project)

    /** What may be done with [change] of the repository at [top]. A renamed file shows the content of both names. */
    public fun locate(top: String, change: GitChange): LocatedChange {
        val paths = listOfNotNull(change.path, change.oldPath).map { "${top.trimEnd('/')}/$it" }
        val access = paths.map(rules::accessTo)
        val readable = ReadableChange(change)
        return when {
            PathAccess.Protected in access -> LocatedChange.Refused
            PathAccess.Outside in access -> LocatedChange.Outside(paths[access.indexOf(PathAccess.Outside)], readable)
            else -> LocatedChange.Readable(readable)
        }
    }

    public suspend fun diff(change: ReadableChange): Outcome<ChangeDiff, HostError> =
        git.diff(rules.project, change.change)
}
