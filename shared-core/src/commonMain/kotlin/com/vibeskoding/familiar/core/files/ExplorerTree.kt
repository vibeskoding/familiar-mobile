package com.vibeskoding.familiar.core.files

/** What a node of the tree is. A [Special] one is a pipe, a socket or a device: it is listed and never read. */
public enum class NodeKind { File, Folder, Link, Special }

/** One entry of a folder; [path] is absolute, and both texts are untrusted. */
public data class FileNode(
    val path: String,
    val name: String,
    val kind: NodeKind,
    val size: Long = 0L,
    val modifiedAtMillis: Long = 0L,
)

/** Why a folder shows no entries. */
public enum class FolderProblem { NotAllowed, NotFound, NotConnected, Failed }

/** What is known about one open folder. */
public sealed interface FolderContent {
    public data object Loading : FolderContent

    /** [nodes] are in display order. */
    public data class Entries(val nodes: List<FileNode>) : FolderContent

    public data class Broken(val problem: FolderProblem) : FolderContent
}

/** Text a folder shows instead of entries. */
public sealed interface FolderNote {
    public data object Loading : FolderNote

    public data object Empty : FolderNote

    public data class Problem(val problem: FolderProblem) : FolderNote

    /** [count] more entries are known and not shown yet. */
    public data class More(val count: Int) : FolderNote
}

/** One line of the tree. [parent] is the index of the row of its folder, or null at the top level. */
public sealed interface TreeRow {
    public val level: Int
    public val parent: Int?

    /** Stays the same while the row exists, for a lazy list. */
    public val key: String

    public data class Node(
        val node: FileNode,
        override val level: Int,
        override val parent: Int?,
        val expanded: Boolean,
        val mark: GitMark?,
        /** The most urgent change inside a folder. */
        val inside: GitMark?,
        val locked: Boolean,
    ) : TreeRow {
        override val key: String get() = node.path
        val isFolder: Boolean get() = node.kind == NodeKind.Folder
    }

    public data class Note(
        val folder: String,
        val note: FolderNote,
        override val level: Int,
        override val parent: Int?,
    ) : TreeRow {
        override val key: String get() = "$folder/\u0000"
    }
}

/** Folders first, then files, each in natural name order. O(n log n). */
public fun displayOrder(nodes: List<FileNode>): List<FileNode> =
    nodes.sortedWith(compareBy<FileNode> { it.kind != NodeKind.Folder }.thenBy(fileNameOrder) { it.name })

/** Entries of one folder that show before the person asks for more; it keeps a huge folder quick to open. */
public const val FOLDER_PAGE: Int = 500

/** Everything the tree is drawn from. [contents] and [shown] are by folder path, [expanded] holds the open folders. */
public data class ExplorerTree(
    val root: String,
    val contents: Map<String, FolderContent> = emptyMap(),
    val expanded: Set<String> = emptySet(),
    val shown: Map<String, Int> = emptyMap(),
    /** The repository's top folder and its status, or null without one. */
    val git: RepositoryStatus? = null,
) {
    /** The rows from top to bottom. O(rows + changes in open folders) time and space. */
    public fun rows(): List<TreeRow> = RowBuilder(this).build()

    /** Opens or closes the folder [path]. */
    public fun toggled(path: String): ExplorerTree =
        copy(expanded = if (path in expanded) expanded - path else expanded + path)

    /** Shows the next page of the folder [path]. */
    public fun withMore(path: String): ExplorerTree =
        copy(shown = shown + (path to (shown[path] ?: FOLDER_PAGE) + FOLDER_PAGE))
}

/** A git [status] and the real path of the top folder of its repository. */
public class RepositoryStatus(public val top: String, public val status: GitStatus) {
    internal fun markOf(path: String): GitMark? = path.below(top)?.let(status::markOf)

    internal fun worstIn(path: String): GitMark? = path.below(top)?.let(status::worstIn)

    /** The deleted files of [folder], which the computer no longer lists. */
    internal fun deletedIn(folder: String): List<FileNode> = path(folder).map { name ->
        FileNode("${folder.trimEnd('/')}/$name", name, NodeKind.File)
    }

    private fun path(folder: String): List<String> = folder.below(top)?.let(status::deletedIn).orEmpty()
}

private class RowBuilder(private val tree: ExplorerTree) {
    private val rows = ArrayList<TreeRow>()

    fun build(): List<TreeRow> {
        addFolder(tree.root, level = 0, parent = null)
        return rows
    }

    private fun addFolder(path: String, level: Int, parent: Int?) {
        when (val content = tree.contents[path] ?: FolderContent.Loading) {
            FolderContent.Loading -> rows += TreeRow.Note(path, FolderNote.Loading, level, parent)

            is FolderContent.Broken ->
                rows += TreeRow.Note(path, FolderNote.Problem(content.problem), level, parent)

            is FolderContent.Entries -> addEntries(path, withDeleted(path, content.nodes), level, parent)
        }
    }

    private fun withDeleted(folder: String, nodes: List<FileNode>): List<FileNode> {
        val deleted = tree.git?.deletedIn(folder).orEmpty()
        if (deleted.isEmpty()) return nodes
        val present = nodes.mapTo(HashSet()) { it.name }
        return displayOrder(nodes + deleted.filter { it.name !in present })
    }

    private fun addEntries(folder: String, nodes: List<FileNode>, level: Int, parent: Int?) {
        val visible = tree.shown[folder] ?: FOLDER_PAGE
        for (node in nodes.take(visible)) addNode(node, level, parent)
        when {
            nodes.isEmpty() -> rows += TreeRow.Note(folder, FolderNote.Empty, level, parent)
            nodes.size > visible -> rows += TreeRow.Note(folder, FolderNote.More(nodes.size - visible), level, parent)
        }
    }

    private fun addNode(node: FileNode, level: Int, parent: Int?) {
        val open = node.path in tree.expanded && node.kind == NodeKind.Folder
        rows += TreeRow.Node(
            node = node,
            level = level,
            parent = parent,
            expanded = open,
            mark = tree.git?.markOf(node.path),
            inside = tree.git?.worstIn(node.path),
            locked = isSecretName(node.name),
        )
        if (open) addFolder(node.path, level + 1, rows.lastIndex)
    }
}

/** Folder rows that stay in view, at most. */
public const val MAX_PINNED: Int = 3

/**
 * The indexes of the folder rows to pin while the row at [first] is the first one in view: the outermost folders above
 * it, at most [MAX_PINNED] (US-059.4). O(depth).
 */
public fun List<TreeRow>.pinnedAbove(first: Int): List<Int> =
    generateSequence(getOrNull(first)?.parent) { get(it).parent }.toList().asReversed().take(MAX_PINNED)
