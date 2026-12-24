package com.vibeskoding.familiar.host.files

import com.vibeskoding.familiar.core.files.ChangeSize
import com.vibeskoding.familiar.core.files.GitChange
import com.vibeskoding.familiar.core.files.RepositoryStatus
import com.vibeskoding.familiar.core.files.parseGitCounts
import com.vibeskoding.familiar.core.files.parseGitStatus
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.core.text.shellQuote
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.transport.HostTransport
import com.vibeskoding.familiar.host.transport.ScriptOutput
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** What git answered about a folder. */
public sealed interface GitAnswer {
    public data class Known(val status: RepositoryStatus) : GitAnswer

    public data object NotARepository : GitAnswer

    /** The computer has no git. */
    public data object NoGit : GitAnswer

    /** Git took longer than its budget; the Explorer says "Many changes" and shows no marks. */
    public data object TooSlow : GitAnswer
}

/** The last commit of a branch. */
public data class LastCommit(val subject: String, val atSeconds: Long)

/** `git status` runs after every change of a file, so it may not cost more than this. */
private val STATUS_TIMEOUT: Duration = 5.seconds

/** The person waits for a diff, also for that of a large file. */
private val DIFF_TIMEOUT: Duration = 20.seconds

private const val END = '\u0000'

/** Reads the state of a repository on the computer; it never changes one. */
public class GitReader(private val transport: HostTransport) {
    /** The changes of the repository around the folder [project]. */
    public suspend fun status(project: String): Outcome<GitAnswer, HostError> =
        when (val answer = run(STATUS_SCRIPT, STATUS_TIMEOUT, project)) {
            is Outcome.Success -> Outcome.Success(answerOf(answer.value))

            is Outcome.Failure ->
                if (answer.error == HostError.TimedOut) Outcome.Success(GitAnswer.TooSlow) else answer
        }

    /** The last commit of the branch, or null when it has none. */
    public suspend fun lastCommit(project: String): Outcome<LastCommit?, HostError> =
        run(LAST_COMMIT_SCRIPT, STATUS_TIMEOUT, project).map(::commitOf)

    /** How many lines changed in each file since the last commit, by path. */
    public suspend fun counts(project: String): Outcome<Map<String, ChangeSize>, HostError> =
        run(COUNTS_SCRIPT, DIFF_TIMEOUT, project).map { parseGitCounts(it.stdout) }

    /** What changed in one file since the last commit. Only [ProjectChanges] asks, after the rules allowed it. */
    internal suspend fun diff(project: String, change: GitChange): Outcome<ChangeDiff, HostError> =
        run(DIFF_SCRIPT, DIFF_TIMEOUT, project, change.path, change.oldPath ?: change.path).flatMap(::diffOf)

    /** Runs [script] in the repository of the first of the [arguments]. */
    private suspend fun run(
        script: String,
        timeout: Duration,
        vararg arguments: String,
    ): Outcome<ScriptOutput, HostError> {
        val words = arguments.map { shellQuote(it).getOrNull() ?: return Outcome.Failure(ZERO_IN_NAME) }
        val lines = listOf("set -- ${words.joinToString(" ")}", ENTER_REPOSITORY, script)
        return transport.run(lines.joinToString("\n"), timeout).flatMap { output ->
            if (output.exitCode == EXIT_STARTS_PROGRAM) Outcome.Failure(STARTS_PROGRAM) else Outcome.Success(output)
        }
    }
}

private val ZERO_IN_NAME = HostError.Rejected("a file or folder name holds a zero character")
private val STARTS_PROGRAM = HostError.Rejected("this git is too old to keep programs of the repository from running")

private fun answerOf(output: ScriptOutput): GitAnswer = when (output.exitCode) {
    0 -> {
        val top = output.stdout.substringBefore(END)
        val status = parseGitStatus(output.stdout.substringAfter(END, ""), MAX_CHANGED_PATHS)
        GitAnswer.Known(RepositoryStatus(top, status))
    }

    EXIT_NO_GIT -> GitAnswer.NoGit

    else -> GitAnswer.NotARepository
}

private fun commitOf(output: ScriptOutput): LastCommit? {
    val seconds = output.stdout.substringBefore(' ').toLongOrNull()
    return if (output.exitCode == 0 && seconds != null) {
        LastCommit(output.stdout.substringAfter(' ').trimEnd('\n'), seconds)
    } else {
        null
    }
}

private const val DIFF_FIELDS = 3

/** Each line of a content starts with its mark, so these two can only come from git itself. */
private const val HUNK = "\n@@"
private const val BINARY = "\nBinary files "

private fun diffOf(output: ScriptOutput): Outcome<ChangeDiff, HostError> {
    val fields = output.stdout.split(END, limit = DIFF_FIELDS)
    val answer = fields.getOrNull(2)
    val ending = answer?.substringAfterLast(END, "").orEmpty()
    val failed = output.exitCode != 0 || (ending != DIFF_DONE && ending.startsWith("exit "))
    return if (answer == null || failed) {
        Outcome.Failure(NO_DIFF)
    } else {
        val complete = ending == DIFF_DONE
        // The last line of a diff that was cut may be half a line.
        val diff = if (complete) answer.substringBeforeLast(END) else answer.substringBeforeLast('\n') + "\n"
        val content = when {
            HUNK in diff -> ChangeDiff.Text(diff, complete)
            BINARY in diff -> ChangeDiff.Binary(fields[0].trim().toLongOrNull(), fields[1].trim().toLongOrNull())
            else -> ChangeDiff.NoLines
        }
        Outcome.Success(content)
    }
}

private val NO_DIFF = HostError.Failed("git did not compare the file")
