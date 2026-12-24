package com.vibeskoding.familiar.app.presentation.files

import com.vibeskoding.familiar.core.files.FileNode
import com.vibeskoding.familiar.core.files.FolderContent
import com.vibeskoding.familiar.core.files.FolderProblem
import com.vibeskoding.familiar.core.files.GitBranch
import com.vibeskoding.familiar.core.files.PathRules
import com.vibeskoding.familiar.core.files.RepositoryStatus
import com.vibeskoding.familiar.core.files.below
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.fold
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.core.result.mapError
import com.vibeskoding.familiar.host.files.FileError
import com.vibeskoding.familiar.host.files.GitAnswer
import com.vibeskoding.familiar.host.files.Located
import com.vibeskoding.familiar.host.files.ReadableEntry

/** What a tapped entry turned out to be. */
internal sealed interface Finding {
    data class Entry(val node: FileNode) : Finding

    data class LeavesProject(val target: String) : Finding

    data object Protected : Finding

    data class Broken(val problem: FolderProblem) : Finding
}

/** The marks for the tree and the line above it, read together. */
internal class GitView(val status: RepositoryStatus?, val line: GitLine)

private fun GitAnswer.toView(): GitView = when (this) {
    is GitAnswer.Repository -> {
        val git = status.status
        GitView(status, GitLine.Branch(git.branch, git.changes.size.takeIf { git.complete }))
    }

    GitAnswer.TooSlow -> GitView(null, GitLine.Branch(GitBranch(), changes = null))

    GitAnswer.NoGit, GitAnswer.NotARepository -> GitView(null, GitLine.Hidden)
}

/** Reads what the Explorer shows. It opens the project on the first use and again after the connection was lost. */
internal class ExplorerSource(private val open: suspend () -> Outcome<OpenProject, FileError>) {
    private var project: OpenProject? = null

    /** Folders and files outside the project the person agreed to; what is below one is not asked again. */
    private val agreed = mutableSetOf<String>()

    suspend fun rules(): Outcome<PathRules, FolderProblem> = opened().map { it.files.rules }

    fun agree(target: String) {
        agreed += target
    }

    private suspend fun opened(): Outcome<OpenProject, FolderProblem> {
        val known = project
        if (known != null) return Outcome.Success(known)
        return open().map { it.also { opened -> project = opened } }.mapError { it.toProblem() }
    }

    suspend fun folder(path: String): FolderContent = when (val found = locate(path)) {
        is Outcome.Failure -> FolderContent.Broken(found.error)

        is Outcome.Success -> found.value.allowed()?.let { entry ->
            opened().flatMap { it.files.children(entry).mapError(::problemOf) }
                .fold(FolderContent::Entries, FolderContent::Broken)
        } ?: FolderContent.Broken(FolderProblem.NotAllowed)
    }

    suspend fun find(path: String): Finding = when (val found = locate(path)) {
        is Outcome.Failure -> Finding.Broken(found.error)
        is Outcome.Success -> found.value.toFinding()
    }

    suspend fun git(): GitView? {
        val opened = opened().getOrNull() ?: return null
        return opened.git.status(opened.root).getOrNull()?.toView()
    }

    suspend fun lastCommit(): CommitFacts? {
        val opened = opened().getOrNull() ?: return null
        return opened.git.lastCommit(opened.root).getOrNull()?.let { CommitFacts(it.subject, it.atSeconds) }
    }

    private suspend fun locate(path: String): Outcome<Located, FolderProblem> = when (val opened = opened()) {
        is Outcome.Failure -> opened
        is Outcome.Success -> opened.value.files.locate(path).mapError(::problemOf)
    }

    /** The next use connects again when the connection is gone. */
    private fun problemOf(error: FileError): FolderProblem =
        error.toProblem().also { if (it == FolderProblem.NotConnected) project = null }

    private fun Located.allowed(): ReadableEntry? = when (this) {
        is Located.Readable -> entry
        is Located.Outside -> agreed().takeIf { this@ExplorerSource.agreed.any { target.below(it) != null } }
        Located.Refused -> null
    }

    private fun Located.toFinding(): Finding = when (this) {
        is Located.Readable -> Finding.Entry(entry.node)
        is Located.Outside -> allowed()?.let { Finding.Entry(it.node) } ?: Finding.LeavesProject(target)
        Located.Refused -> Finding.Protected
    }
}
