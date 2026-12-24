package com.vibeskoding.familiar.app.presentation.files

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.core.files.ExplorerTree
import com.vibeskoding.familiar.core.files.FileNode
import com.vibeskoding.familiar.core.files.FolderProblem
import com.vibeskoding.familiar.core.files.GitBranch
import com.vibeskoding.familiar.core.files.TreeRow

/** The line above the tree. */
sealed interface GitLine {
    /** No repository, or git is missing: the line is not shown. */
    data object Hidden : GitLine

    /** [changes] is null for "Many changes": git was too slow, or there are more changes than are counted. */
    data class Branch(val branch: GitBranch, val changes: Int?) : GitLine
}

/** The commit the branch details show. */
data class CommitFacts(val subject: String, val atSeconds: Long)

/** Something that waits for the person, over the tree. */
sealed interface ExplorerPrompt {
    /** The link [node] leads out of the project, to [target]. */
    data class LeavesProject(val node: FileNode, val target: String) : ExplorerPrompt

    data class Details(val node: FileNode) : ExplorerPrompt

    /** [commit] is null while it loads and when there is none. */
    data class Branch(val branch: GitBranch, val commit: CommitFacts?) : ExplorerPrompt

    data object Protected : ExplorerPrompt

    data class CannotOpen(val node: FileNode, val problem: FolderProblem) : ExplorerPrompt
}

/** Everything the Explorer shows. [tree] is null until the project is open, and then [problem] may say why not. */
@Immutable
data class ExplorerState(
    val tree: ExplorerTree? = null,
    val rows: List<TreeRow> = emptyList(),
    val git: GitLine = GitLine.Hidden,
    val problem: FolderProblem? = null,
    val prompt: ExplorerPrompt? = null,
)
