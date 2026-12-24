package com.vibeskoding.familiar.app.presentation.files

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vibeskoding.familiar.core.files.ExplorerTree
import com.vibeskoding.familiar.core.files.FileNode
import com.vibeskoding.familiar.core.files.FolderContent
import com.vibeskoding.familiar.core.files.FolderProblem
import com.vibeskoding.familiar.core.files.NodeKind
import com.vibeskoding.familiar.core.files.TreeRow
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.files.FileError
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** Several tool results in a row cause one refresh. */
private val SETTLE: Duration = 500.milliseconds

/** Changes from outside the session show after at most this long while the Explorer is in view. */
private val REFRESH_EVERY: Duration = 10.seconds

/** What the person did in the Explorer. */
sealed interface ExplorerEvent {
    data class Choose(val row: TreeRow.Node) : ExplorerEvent

    data class ShowMore(val folder: String) : ExplorerEvent

    data class ShowDetails(val node: FileNode) : ExplorerEvent

    data class ShowBranch(val line: GitLine.Branch) : ExplorerEvent

    /** Yes to the question about a link that leaves the project. */
    data class Follow(val question: ExplorerPrompt.LeavesProject) : ExplorerEvent

    data object Dismiss : ExplorerEvent

    data object Refresh : ExplorerEvent
}

/**
 * State holder of the Explorer (pattern: MVVM, unidirectional data flow). [activity] emits when the session may have
 * changed files. [compute] builds the rows of large trees off the main thread.
 */
class ExplorerModel(
    open: suspend () -> Outcome<OpenProject, FileError>,
    private val activity: Flow<Unit>,
    private val compute: CoroutineDispatcher,
) : ViewModel() {
    private val source = ExplorerSource(open)
    private val current = MutableStateFlow(ExplorerState())
    val state: StateFlow<ExplorerState> = current.asStateFlow()

    private val chosen = Channel<String>(Channel.BUFFERED)

    /** Real paths of the files the person chose; the screen opens each one once. */
    val openFiles: Flow<String> = chosen.receiveAsFlow()

    /** One edit of the tree at a time: the rows are built between reading and writing it. */
    private val editing = Mutex()
    private var loading: Job? = null

    init {
        load()
    }

    fun onEvent(event: ExplorerEvent) {
        when (event) {
            is ExplorerEvent.Choose -> choose(event.row)

            is ExplorerEvent.ShowMore -> viewModelScope.launch { change { it.withMore(event.folder) } }

            is ExplorerEvent.ShowDetails -> prompt(ExplorerPrompt.Details(event.node))

            is ExplorerEvent.ShowBranch -> showBranch(event.line)

            is ExplorerEvent.Follow -> {
                source.agree(event.question.target)
                prompt(null)
                viewModelScope.launch { follow(event.question.node) }
            }

            ExplorerEvent.Dismiss -> prompt(null)

            ExplorerEvent.Refresh -> load()
        }
    }

    /** Keeps the tree true for as long as it runs; the screen runs it while it is in view. */
    suspend fun keepFresh(): Unit = coroutineScope {
        launch {
            activity.collectLatest {
                delay(SETTLE)
                load()
            }
        }
        while (true) {
            delay(REFRESH_EVERY)
            load()
        }
    }

    private fun load() {
        if (loading?.isActive != true) loading = viewModelScope.launch { refresh() }
    }

    /** Reads every open folder and git again. What was read before stays in view when the connection is gone. */
    private suspend fun refresh() {
        when (val rules = source.rules()) {
            is Outcome.Failure -> current.update { it.copy(problem = rules.error) }

            is Outcome.Success -> {
                val tree = current.value.tree ?: ExplorerTree(rules.value)
                val contents = (tree.expanded + tree.root).associateWith { source.folder(it) }
                val lost = contents.values.any { it == FolderContent.Broken(FolderProblem.NotConnected) }
                current.update { it.copy(problem = FolderProblem.NotConnected.takeIf { lost }) }
                if (!lost || current.value.tree == null) change(tree) { it.copy(contents = it.contents + contents) }
                source.git()?.let { git ->
                    change { it.copy(git = git.status) }
                    current.update { it.copy(git = git.line) }
                }
            }
        }
    }

    private suspend fun change(first: ExplorerTree? = null, edit: (ExplorerTree) -> ExplorerTree) = editing.withLock {
        val tree = (current.value.tree ?: first)?.let(edit) ?: return@withLock
        val rows = withContext(compute) { tree.rows() }
        current.update { it.copy(tree = tree, rows = rows) }
    }

    private fun choose(row: TreeRow.Node) {
        when {
            row.locked -> prompt(ExplorerPrompt.Protected)

            row.isFolder -> viewModelScope.launch {
                change { it.toggled(row.node.path) }
                if (!row.expanded) readFolder(row.node.path)
            }

            row.node.kind == NodeKind.Special -> prompt(ExplorerPrompt.Details(row.node))

            else -> viewModelScope.launch { follow(row.node) }
        }
    }

    private suspend fun readFolder(path: String) {
        val content = source.folder(path)
        change { it.copy(contents = it.contents + (path to content)) }
    }

    private suspend fun follow(node: FileNode) {
        when (val found = source.find(node.path)) {
            is Finding.Broken -> prompt(ExplorerPrompt.CannotOpen(node, found.problem))

            is Finding.LeavesProject -> prompt(ExplorerPrompt.LeavesProject(node, found.target))

            Finding.Protected -> prompt(ExplorerPrompt.Protected)

            is Finding.Entry -> when (found.node.kind) {
                NodeKind.File -> chosen.send(found.node.path)

                NodeKind.Folder -> {
                    change { it.copy(expanded = it.expanded + node.path) }
                    readFolder(node.path)
                }

                NodeKind.Link, NodeKind.Special -> prompt(ExplorerPrompt.Details(found.node))
            }
        }
    }

    private fun showBranch(line: GitLine.Branch) {
        prompt(ExplorerPrompt.Branch(line.branch, commit = null))
        viewModelScope.launch {
            val commit = source.lastCommit()
            current.update { state ->
                val shown = state.prompt as? ExplorerPrompt.Branch
                if (shown == null) state else state.copy(prompt = shown.copy(commit = commit))
            }
        }
    }

    private fun prompt(prompt: ExplorerPrompt?) = current.update { it.copy(prompt = prompt) }
}
