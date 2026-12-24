package com.vibeskoding.familiar.app.ui.chat

import androidx.activity.ComponentDialog
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vibeskoding.familiar.app.presentation.chat.AgentDetail
import com.vibeskoding.familiar.app.presentation.chat.AgentDoing
import com.vibeskoding.familiar.app.presentation.chat.AgentLine
import com.vibeskoding.familiar.app.presentation.chat.AgentPlace
import com.vibeskoding.familiar.app.presentation.chat.AgentReport
import com.vibeskoding.familiar.app.presentation.chat.AgentWork
import com.vibeskoding.familiar.app.presentation.chat.AgentsState
import com.vibeskoding.familiar.app.presentation.chat.ChatProblem
import com.vibeskoding.familiar.app.presentation.chat.ChatRow
import com.vibeskoding.familiar.app.presentation.chat.Expansion
import com.vibeskoding.familiar.app.presentation.chat.Older
import com.vibeskoding.familiar.app.presentation.chat.StepKind
import com.vibeskoding.familiar.app.presentation.chat.StepOutcome
import com.vibeskoding.familiar.core.render.MarkdownBlock
import com.vibeskoding.familiar.core.render.RichLine
import com.vibeskoding.familiar.core.transcript.AgentCount
import com.vibeskoding.familiar.core.transcript.AgentId
import com.vibeskoding.familiar.core.transcript.AgentState
import com.vibeskoding.familiar.core.transcript.ToolKind
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import kotlin.test.assertEquals
import kotlin.test.assertIs

private const val NOW = 1_798_113_600_000L

/** Every state of the panel on a phone; [AgentsPanelWideTest] runs the same on a wide window. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w320dp-h640dp")
open class AgentsPanelTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()
    private var place by mutableStateOf<AgentPlace>(AgentPlace.List)

    private val actions = AgentsActions(
        onClose = { events += "close" },
        onList = { events += "list" },
        onOpen = { events += "open $it" },
        onToggle = { events += "toggle $it" },
        onShowAllCalls = { events += "all" },
        onRetry = { events += "retry" },
        onOpenLink = { events += "link $it" },
    )

    /** Only then does a row take the focus. */
    @Before
    fun useAKeyboard() = InstrumentationRegistry.getInstrumentation().setInTouchMode(false)

    private fun show(state: AgentsState, at: AgentPlace = AgentPlace.List) {
        place = at
        compose.setContent {
            FamiliarTheme { AgentsPanel(place, state, MainAgent("My session", working = null), actions) { NOW } }
        }
    }

    private fun line(id: String, state: AgentState = AgentState.Done, title: String = "Agent $id") = AgentLine(
        id = checkNotNull(AgentId.parse(id)),
        state = state,
        depth = 0,
        title = title,
        type = "Explore",
        model = "Opus 5.5",
        doing = AgentDoing(ToolKind.Run, "npm test"),
        startedAtMillis = NOW - 65_000L,
        millis = 5_000L,
        tokens = 1_200L,
        tools = 3L,
    )

    @Test
    fun aSessionWithoutAgentsSaysSo() {
        show(AgentsState.Content(emptyList(), emptyList(), AgentCount(0, 0)))
        compose.onNodeWithText("No agents yet").assertIsDisplayed()
        compose.onNodeWithText("My session").assertIsDisplayed()
        compose.onNodeWithText("Not working").assertIsDisplayed()
    }

    @Test
    fun anAgentIsOneButtonThatSaysAllAboutIt() {
        val lines = listOf(line("a", AgentState.Running), line("b", AgentState.Failed, title = ""))
        show(AgentsState.Content(lines, lines, AgentCount(2, 1), ChatProblem.NotConnected))
        compose.onNodeWithText("2 agents · 1 running").assertIsDisplayed()
        compose.onNodeWithContentDescription("Agent a · Running · Running a command… npm test · 1m 5s · 1.2k tokens")
            .assertIsDisplayed().performClick()
        compose.onNodeWithContentDescription("Agent without a name · Failed · 5s · 1.2k tokens")
            .performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf("open a", "open b"), events)
    }

    @Test
    fun theEarlierAgentsShowWhenAsked() {
        val lines = List(12) { line("a$it") }
        show(AgentsState.Content(lines, lines.take(10), AgentCount(12, 0)))
        compose.onNodeWithText("12 agents").assertIsDisplayed()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("2 earlier agents"))
        compose.onNodeWithText("2 earlier agents").performClick()
        compose.onNode(hasScrollAction()).performScrollToNode(hasContentDescription("Agent a11", substring = true))
        compose.onAllNodesWithText("2 earlier agents").assertCountEquals(0)
    }

    @Test
    fun aFailureCanBeTriedAgain() {
        show(AgentsState.Failed(ChatProblem.TooSlow))
        compose.onNodeWithText("Try again").performClick()
        assertEquals(listOf("retry"), events)
    }

    private fun reply(key: String, text: String) = ChatRow.Reply(key, MarkdownBlock.Paragraph(RichLine(text)))

    private fun work(older: Older, report: AgentReport = AgentReport.Written(listOf(reply("0", "All good")))) =
        AgentWork.Content(
            report = report,
            prompt = listOf(reply("0", "Look around")),
            calls = listOf(ChatRow.Step("0/tool0", StepKind.Tool, "Bash", "ls", StepOutcome.Done, Expansion.Closed)),
            shown = 1,
            total = 3L,
            older = older,
        )

    @Test
    fun oneAgentShowsWhatItWasAskedDidAndAnswered() {
        show(AgentsState.Loading, AgentPlace.One(AgentDetail(line("a"), work(Older.More))))
        compose.onNodeWithText("Finished · 5s · 1.2k tokens · 3 tool calls").assertIsDisplayed()
        compose.onNodeWithText("Explore · Opus 5.5").assertIsDisplayed()
        compose.onNodeWithText("Look around").assertIsDisplayed()
        compose.onNodeWithText("Tool calls (1 of 3)").assertIsDisplayed()
        compose.onNodeWithText("Show all").performClick()
        compose.onNodeWithText("ls").performClick()
        compose.onNodeWithText("Report").assertIsDisplayed()
        compose.onNodeWithText("All good").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        assertEquals(listOf("all", "toggle 0/tool0", "list"), events)
    }

    @Test
    fun theReportSaysWhyThereIsNone() {
        show(AgentsState.Loading, AgentPlace.One(AgentDetail(line("a"), work(Older.None, AgentReport.Pending))))
        compose.onNodeWithText("Still working").assertIsDisplayed()
        place = AgentPlace.One(AgentDetail(line("a"), work(Older.None, AgentReport.None)))
        compose.onNodeWithText("Ended without a report").assertIsDisplayed()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun backAndEscapeLeaveTheAgentAndNotThePanel() {
        show(AgentsState.Loading, AgentPlace.One(AgentDetail(line("a"), work(Older.None))))
        compose.onAllNodesWithText("Show all").assertCountEquals(0)
        val call = compose.onNodeWithText("ls")
        call.requestFocus().assertIsFocused()
        call.performKeyInput { pressKey(Key.Escape) }
        assertEquals(listOf("list"), events)
        compose.runOnUiThread {
            assertIs<ComponentDialog>(ShadowDialog.getLatestDialog()).onBackPressedDispatcher.onBackPressed()
        }
        compose.onNodeWithContentDescription("Close").performClick()
        assertEquals(listOf("list", "list", "close"), events)
    }

    @Test
    fun anAgentThatIsReadOrCannotBeReadSaysSo() {
        show(AgentsState.Loading, AgentPlace.One(AgentDetail(null, AgentWork.Loading)))
        compose.onNodeWithText("Agent without a name").assertIsDisplayed()
        compose.onNodeWithText("Reading the agents…").assertIsDisplayed()
        place = AgentPlace.One(AgentDetail(line("a"), AgentWork.Failed(ChatProblem.NotFound)))
        compose.onNodeWithText("Try again").performClick()
        place = AgentPlace.One(AgentDetail(line("a"), work(Older.Failed)))
        compose.onNodeWithText("Try again").performClick()
        assertEquals(listOf("retry", "all"), events)
        place = AgentPlace.Closed
        compose.onAllNodesWithText("Agent a").assertCountEquals(0)
    }
}
