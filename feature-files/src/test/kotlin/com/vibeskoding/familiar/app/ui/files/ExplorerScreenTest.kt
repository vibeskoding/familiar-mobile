package com.vibeskoding.familiar.app.ui.files

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.presentation.files.ExplorerEvent
import com.vibeskoding.familiar.app.presentation.files.ExplorerPrompt
import com.vibeskoding.familiar.app.presentation.files.ExplorerState
import com.vibeskoding.familiar.app.presentation.files.GitLine
import com.vibeskoding.familiar.core.files.AgentPlaces
import com.vibeskoding.familiar.core.files.ExplorerTree
import com.vibeskoding.familiar.core.files.FileNode
import com.vibeskoding.familiar.core.files.FolderContent
import com.vibeskoding.familiar.core.files.FolderProblem
import com.vibeskoding.familiar.core.files.GitBranch
import com.vibeskoding.familiar.core.files.GitChange
import com.vibeskoding.familiar.core.files.GitMark
import com.vibeskoding.familiar.core.files.GitStatus
import com.vibeskoding.familiar.core.files.NodeKind
import com.vibeskoding.familiar.core.files.PathRules
import com.vibeskoding.familiar.core.files.RepositoryStatus
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

private const val PHONE = "w360dp-h800dp"
private const val TABLET = "w1280dp-h800dp"
private const val ROOT = "/p"

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = PHONE)
class ExplorerScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<ExplorerEvent>()
    private val called = mutableListOf<String>()
    private val actions = ExplorerActions(
        onBack = { called += "back" },
        onChanges = { called += "changes" },
        onCopyPath = { called += "copy ${it.path}" },
        onMention = { called += "mention ${it.path}" },
    )

    private fun show(state: ExplorerState) = compose.setContent {
        FamiliarTheme { ExplorerScreen(state, { events += it }, actions) }
    }

    private fun file(name: String) = FileNode("$ROOT/$name", name.substringAfterLast('/'), NodeKind.File)

    private val changes = listOf(GitChange("src/a.kt", GitMark.Modified), GitChange("new.txt", GitMark.Untracked))

    private fun content(files: List<FileNode>, expanded: Set<String> = emptySet()): ExplorerState {
        val source = FileNode("$ROOT/src", "src", NodeKind.Folder)
        val tree = ExplorerTree(
            rules = PathRules(ROOT, AgentPlaces(emptySet(), ".agent.json")),
            contents = mapOf(
                ROOT to FolderContent.Entries(listOf(source) + files),
                source.path to FolderContent.Entries(List(60) { file("src/file$it") }),
            ),
            expanded = expanded,
            git = RepositoryStatus(ROOT, GitStatus(GitBranch("main", "origin/main", 2, 1), changes)),
        )
        return ExplorerState(tree, tree.rows(), GitLine.Branch(GitBranch("main", "origin/main", 2, 1), 2))
    }

    private fun showsContent() {
        show(content(listOf(file("new.txt"), file(".env"))))
        compose.onNodeWithContentDescription("src, folder, contains changes, collapsed").assertIsDisplayed()
        compose.onNodeWithContentDescription("new.txt, file, untracked").performClick()
        compose.onNodeWithContentDescription(".env, protected file").assertIsDisplayed()
        compose.onNodeWithText("\u2387 main*").assertIsDisplayed()
        compose.onNodeWithText("\u21912 \u21931").assertIsDisplayed()
        compose.onNodeWithText("2 changes \u203A").performClick()
        assertEquals("new.txt", (events.single() as ExplorerEvent.Choose).row.node.name)
        assertEquals(listOf("changes"), called)
    }

    @Test
    fun contentOnAPhone() = showsContent()

    @Test
    @Config(qualifiers = TABLET)
    fun contentOnATablet() = showsContent()

    @Test
    fun loading() {
        show(ExplorerState())
        compose.onNodeWithText("Loading\u2026").assertIsDisplayed()
    }

    @Test
    fun theProjectCannotOpen() {
        show(ExplorerState(problem = FolderProblem.NotFound))
        compose.onNodeWithText("This no longer exists on the computer.").assertIsDisplayed()
        compose.onNodeWithText("Try again").performClick()
        assertEquals(listOf<ExplorerEvent>(ExplorerEvent.Refresh), events)
    }

    @Test
    fun offlineKeepsTheTree() {
        show(content(listOf(file("new.txt"))).copy(problem = FolderProblem.NotConnected))
        compose.onNodeWithText("Not connected to the computer. This list may be old.").assertIsDisplayed()
        compose.onNodeWithContentDescription("new.txt, file, untracked").assertIsDisplayed()
    }

    @Test
    fun anEmptyProject() {
        val rules = PathRules(ROOT, AgentPlaces(emptySet(), ".agent.json"))
        val empty = ExplorerTree(rules, mapOf(ROOT to FolderContent.Entries(emptyList())))
        show(ExplorerState(empty, empty.rows()))
        compose.onNodeWithText("Empty folder").assertIsDisplayed()
    }

    @Test
    fun anOpenFolderStaysPinnedWhileItsFilesScroll() {
        show(content(emptyList(), expanded = setOf("$ROOT/src")))
        compose.onNodeWithTag(TREE_TAG).performScrollToIndex(30)
        compose.onNodeWithContentDescription("src, folder, contains changes, expanded").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("file2, file").assertCountEquals(0)
    }

    @Test
    fun aLongPressOpensTheMenu() {
        show(content(listOf(file("new.txt"))))
        val row = compose.onNodeWithContentDescription("new.txt, file, untracked")
        row.performSemanticsAction(SemanticsActions.OnLongClick)
        compose.onNodeWithText("Copy path").performClick()
        row.performSemanticsAction(SemanticsActions.OnLongClick)
        compose.onNodeWithText("Mention in chat").performClick()
        row.performSemanticsAction(SemanticsActions.OnLongClick)
        compose.onNodeWithText("Details").performClick()
        assertEquals(listOf("copy /p/new.txt", "mention /p/new.txt"), called)
        assertEquals(1, events.filterIsInstance<ExplorerEvent.ShowDetails>().size)
    }

    @Test
    fun aHostileNameShowsItsHiddenCharacters() {
        show(content(listOf(file("cod\u202Egpj.exe"))))
        compose.onNodeWithContentDescription("cod<U+202E>gpj.exe, file").assertIsDisplayed()
    }

    @Test
    fun theQuestionNamesTheTarget() {
        val question = ExplorerPrompt.LeavesProject(file("out"), "/etc/hosts")
        show(content(emptyList()).copy(prompt = question))
        compose.onNodeWithText("This link leads outside the project: /etc/hosts").assertIsDisplayed()
        compose.onNodeWithText("Open").performClick()
        assertEquals(listOf<ExplorerEvent>(ExplorerEvent.Follow(question)), events)
    }

    @Test
    fun aProtectedFileSaysWhy() {
        show(content(emptyList()).copy(prompt = ExplorerPrompt.Protected))
        compose.onNodeWithText("Protected file. Familiar does not open secrets or sign-in files.").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "in-$PHONE")
    fun indonesian() {
        show(ExplorerState(problem = FolderProblem.NotConnected))
        compose.onNodeWithText("Tidak terhubung ke komputer.").assertIsDisplayed()
    }
}
