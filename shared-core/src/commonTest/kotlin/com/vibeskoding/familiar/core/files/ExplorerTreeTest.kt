package com.vibeskoding.familiar.core.files

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val END = "\u0000"
private const val MANY = 10_000

private fun changed(states: String, path: String) = "1 $states N... 100644 100644 100644 aaaa bbbb $path$END"

private fun folder(path: String) = FileNode(path, path.substringAfterLast('/'), NodeKind.Folder)

private fun file(path: String) = FileNode(path, path.substringAfterLast('/'), NodeKind.File)

class ExplorerTreeTest {
    private val output = "# branch.oid 1234$END# branch.head main$END# branch.upstream origin/main$END" +
        "# branch.ab +2 -1$END" +
        changed(".M", "src/deep/a b.kt") +
        changed("A.", "src/new.kt") +
        changed(".D", "src/gone.kt") +
        "2 R. N... 100644 100644 100644 aaaa bbbb R100 moved.kt${END}old\nname.kt$END" +
        "u UU N... 100644 100644 100644 100644 a b c \u4f60.txt$END" +
        "? drafts/$END! build/$END"

    private val status = parseGitStatus(output, MANY)

    @Test
    fun readsTheBranchLine() {
        assertEquals(GitBranch("main", "origin/main", ahead = 2, behind = 1), status.branch)
        assertNull(parseGitStatus("# branch.head (detached)$END", MANY).branch.name)
        assertTrue(status.complete)
    }

    @Test
    fun readsEveryKindOfChange() {
        val expected = listOf(
            GitChange("src/deep/a b.kt", GitMark.Modified),
            GitChange("src/new.kt", GitMark.Added),
            GitChange("src/gone.kt", GitMark.Deleted),
            GitChange("moved.kt", GitMark.Renamed, oldPath = "old\nname.kt"),
            GitChange("\u4f60.txt", GitMark.Conflict),
            GitChange("drafts/", GitMark.Untracked),
        )
        assertEquals(expected, status.changes)
    }

    @Test
    fun foldersTakeTheMostUrgentChange() {
        assertEquals(GitMark.Deleted, status.worstIn("src"))
        assertEquals(GitMark.Modified, status.worstIn("src/deep"))
        assertEquals(GitMark.Conflict, status.worstIn(""))
        assertNull(status.worstIn("docs"))
        assertNull(status.worstIn("build"))
    }

    @Test
    fun aFolderReportedAsAWholeMarksItsContent() {
        assertEquals(GitMark.Untracked, status.markOf("drafts/x/y.md"))
        assertEquals(GitMark.Ignored, status.markOf("build/out.bin"))
        assertEquals(GitMark.Ignored, status.markOf("build"))
        assertNull(status.markOf("builder/out.bin"))
    }

    @Test
    fun aCutAnswerSaysSo() {
        assertFalse(parseGitStatus("? a$END? b", MANY).complete)
        assertEquals(1, parseGitStatus("? a$END? b", MANY).changes.size)
        val three = "? a$END? b$END? c$END"
        assertTrue(parseGitStatus(three, maxPaths = 3).complete)
        assertFalse(parseGitStatus(three, maxPaths = 2).complete)
        assertEquals(2, parseGitStatus(three, maxPaths = 2).changes.size)
        assertTrue(parseGitStatus("", MANY).changes.isEmpty())
        assertTrue(parseGitStatus("1 broken$END", MANY).changes.isEmpty())
    }

    private val root = "/p"
    private val rules = PathRules(root, AgentPlaces(setOf("/home/me/.agent"), ".agent.json"))
    private val tree = ExplorerTree(
        rules = rules,
        contents = mapOf(
            root to FolderContent.Entries(displayOrder(listOf(file("/p/b.kt"), file("/p/.env"), folder("/p/src")))),
            "/p/src" to FolderContent.Entries(listOf(folder("/p/src/deep"), file("/p/src/new.kt"))),
            "/p/src/deep" to FolderContent.Entries(emptyList()),
        ),
        git = RepositoryStatus(root, status),
    )

    private fun ExplorerTree.nodes() = rows().filterIsInstance<TreeRow.Node>()

    @Test
    fun foldersComeFirstAndSecretsAreLocked() {
        assertEquals(listOf("src", ".env", "b.kt"), tree.copy(git = null).nodes().map { it.node.name })
        assertEquals(listOf(false, true, false), tree.copy(git = null).nodes().map { it.locked })
    }

    @Test
    fun anOpenFolderShowsItsContentAndTheDeletedFiles() {
        val rows = tree.toggled("/p/src").nodes()
        assertEquals(listOf("src", "deep", "gone.kt", "new.kt", ".env", "b.kt"), rows.map { it.node.name })
        assertEquals(listOf(0, 1, 1, 1, 0, 0), rows.map { it.level })
        assertEquals(GitMark.Deleted, rows[2].mark)
        assertEquals(GitMark.Deleted, rows[0].inside)
        assertNull(rows[0].mark)
    }

    @Test
    fun aFolderWithoutEntriesSaysWhy() {
        val opened = tree.toggled("/p/src").toggled("/p/src/deep")
        assertEquals(FolderNote.Empty, opened.rows().filterIsInstance<TreeRow.Note>().single().note)
        assertEquals(FolderNote.Loading, (ExplorerTree(rules).rows().single() as TreeRow.Note).note)
        val broken = ExplorerTree(rules, mapOf(root to FolderContent.Broken(FolderProblem.NotAllowed)))
        assertEquals(FolderNote.Problem(FolderProblem.NotAllowed), (broken.rows().single() as TreeRow.Note).note)
    }

    @Test
    fun aHugeFolderComesInPages() {
        fun of(count: Int) = ExplorerTree(rules, mapOf(root to FolderContent.Entries(List(count) { file("/p/$it") })))
        assertEquals(FOLDER_PAGE, of(FOLDER_PAGE).rows().size)
        val rows = of(FOLDER_PAGE + 1).rows()
        assertEquals(FolderNote.More(1), (rows.last() as TreeRow.Note).note)
        assertEquals(FOLDER_PAGE + 1, of(FOLDER_PAGE + 1).withMore(root).nodes().size)
    }

    @Test
    fun twoLinksToOneFolderKeepTheirOwnRows() {
        fun link(path: String) = FileNode(path, path.substringAfterLast('/'), NodeKind.Link)
        val target = FolderContent.Entries(listOf(file("/other/x")))
        val linked = ExplorerTree(
            rules,
            mapOf(
                root to FolderContent.Entries(listOf(link("/p/a"), link("/p/b"))),
                "/p/a" to target,
                "/p/b" to target,
            ),
            expanded = setOf("/p/a", "/p/b"),
        )
        val rows = linked.rows()
        assertEquals(listOf("/a", "/a/x", "/b", "/b/x"), rows.map { it.key })
        val unopened = linked.copy(contents = linked.contents - "/p/a" - "/p/b")
        assertEquals(listOf(false, false), unopened.nodes().map { it.isFolder })
    }

    @Test
    fun closingAFolderHidesItsContent() {
        assertEquals(tree.rows().size, tree.toggled("/p/src").toggled("/p/src").rows().size)
    }

    @Test
    fun theFoldersAboveTheFirstRowStayPinned() {
        val rows = tree.toggled("/p/src").toggled("/p/src/deep").rows()
        assertEquals(emptyList(), rows.pinnedAbove(0))
        assertEquals(listOf(0), rows.pinnedAbove(1))
        assertEquals(listOf(0, 1), rows.pinnedAbove(2))
        assertEquals(emptyList(), rows.pinnedAbove(rows.size))
    }

    @Test
    fun atMostThreeFoldersArePinned() {
        val paths = listOf("/p/1", "/p/1/2", "/p/1/2/3", "/p/1/2/3/4")
        val contents = (listOf(root) + paths).zip(paths + "/p/1/2/3/4/f").associate { (parent, child) ->
            parent to FolderContent.Entries(listOf(if (child.endsWith("f")) file(child) else folder(child)))
        }
        val rows = ExplorerTree(rules, contents, expanded = paths.toSet()).rows()
        assertEquals(listOf(0, 1, 2), rows.pinnedAbove(4))
    }
}
