package com.vibeskoding.familiar.host.files

import com.vibeskoding.familiar.core.files.RepositoryStatus
import com.vibeskoding.familiar.core.files.parseGitStatus
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.mapError
import com.vibeskoding.familiar.core.text.shellQuote
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.transport.HostTransport
import com.vibeskoding.familiar.host.transport.ScriptOutput
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** What git answered about a folder. */
public sealed interface GitAnswer {
    public data class Repository(val status: RepositoryStatus) : GitAnswer

    public data object NotARepository : GitAnswer

    /** The computer has no git. */
    public data object NoGit : GitAnswer

    /** Git took longer than its budget; the Explorer says "Many changes" and shows no marks. */
    public data object TooSlow : GitAnswer
}

/** The last commit of a branch. */
public data class LastCommit(val subject: String, val atSeconds: Long)

private const val EXIT_NO_FOLDER = 3
private const val EXIT_NO_GIT = 4
private const val EXIT_NO_REPOSITORY = 5

/** `git status` runs after every change of a file, so it may not cost more than this. */
private val STATUS_TIMEOUT: Duration = 5.seconds

/** Caps of one answer: they bound the memory of the phone, and the line says when one was reached. */
private const val MAX_CHANGED_PATHS = 10_000
private const val MAX_STATUS_BYTES = 2 * 1024 * 1024

private const val END = '\u0000'

/**
 * Enters `$1` and finds the repository. Git never waits for a lock the agent holds, never starts a program that the
 * repository names, and never asks for a password.
 */
private val ENTER_REPOSITORY = """
    cd -- "${'$'}1" || exit $EXIT_NO_FOLDER
    command -v git >/dev/null 2>&1 || exit $EXIT_NO_GIT
    export LC_ALL=C GIT_OPTIONAL_LOCKS=0 GIT_TERMINAL_PROMPT=0
    git() { command git -c core.fsmonitor=false -c core.quotePath=false --no-pager "${'$'}@"; }
    top=$(git rev-parse --show-toplevel 2>/dev/null) || exit $EXIT_NO_REPOSITORY
""".trimIndent()

private val STATUS_SCRIPT = """
    printf '%s\0' "${'$'}top"
    git status --porcelain=v2 -z --branch --ignored | head -c $MAX_STATUS_BYTES
""".trimIndent()

private const val LAST_COMMIT_SCRIPT = "git log -1 --format='%ct %s'"

/** Reads the state of a repository on the computer; it never changes one. */
public class GitReader(private val transport: HostTransport) {
    /** The changes of the repository around the folder [project]. */
    public suspend fun status(project: String): Outcome<GitAnswer, HostError> =
        when (val answer = run(project, STATUS_SCRIPT)) {
            is Outcome.Success -> Outcome.Success(answerOf(answer.value))

            is Outcome.Failure ->
                if (answer.error == HostError.TimedOut) Outcome.Success(GitAnswer.TooSlow) else answer
        }

    /** The last commit of the branch, or null when it has none. */
    public suspend fun lastCommit(project: String): Outcome<LastCommit?, HostError> =
        when (val answer = run(project, LAST_COMMIT_SCRIPT)) {
            is Outcome.Success -> Outcome.Success(commitOf(answer.value))
            is Outcome.Failure -> answer
        }

    private suspend fun run(project: String, script: String): Outcome<ScriptOutput, HostError> = shellQuote(project)
        .mapError { HostError.Rejected("the folder name holds a zero character") }
        .flatMap { folder ->
            val lines = listOf("set -- $folder", ENTER_REPOSITORY, script)
            transport.run(lines.joinToString("\n"), STATUS_TIMEOUT)
        }
}

private fun answerOf(output: ScriptOutput): GitAnswer = when (output.exitCode) {
    0 -> {
        val top = output.stdout.substringBefore(END)
        val status = parseGitStatus(output.stdout.substringAfter(END, ""), MAX_CHANGED_PATHS)
        GitAnswer.Repository(RepositoryStatus(top, status))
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
